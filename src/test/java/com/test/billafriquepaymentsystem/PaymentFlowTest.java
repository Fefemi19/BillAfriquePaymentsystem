package com.test.billafriquepaymentsystem;

import com.test.billafriquepaymentsystem.Infrastructure.repo.LedgerEntryRepository;
import com.test.billafriquepaymentsystem.Infrastructure.repo.PaymentRepository;
import com.test.billafriquepaymentsystem.Infrastructure.repo.WalletRepository;
import com.test.billafriquepaymentsystem.Infrastructure.services.BillerClient;
import com.test.billafriquepaymentsystem.Models.enums.BillerOutcome;
import com.test.billafriquepaymentsystem.Infrastructure.services.BillerResult;
import com.test.billafriquepaymentsystem.Infrastructure.services.PaymentReconciler;
import com.test.billafriquepaymentsystem.Infrastructure.services.PaymentService;
import com.test.billafriquepaymentsystem.Infrastructure.services.PaymentTransService;
import com.test.billafriquepaymentsystem.Models.Payment;
import com.test.billafriquepaymentsystem.Models.enums.LedgerType;
import com.test.billafriquepaymentsystem.Models.enums.PaymentStatus;
import com.test.billafriquepaymentsystem.Models.request.PayBillRequest;
import com.test.billafriquepaymentsystem.Models.response.PaymentResponse;
import com.test.billafriquepaymentsystem.utilities.exception.InsufficientFundsException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest(properties = {
        // fresh in-memory database, so tests never touch ./data
        "spring.datasource.url=jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1",
        // keep the background job quiet, tests call it by hand
        "reconciler.interval-ms=3600000"
})
class PaymentFlowTest {

    private static final long WALLET = 1L;         // Ada, 50,000
    private static final long SMALL_WALLET = 3L;   // Zainab, 500 (used only by the concurrency test)

    @Autowired PaymentService paymentService;
    @Autowired PaymentTransService transService;
    @Autowired PaymentReconciler reconciler;
    @Autowired WalletRepository walletRepository;
    @Autowired PaymentRepository paymentRepository;
    @Autowired LedgerEntryRepository ledgerEntryRepository;

    @MockitoBean BillerClient billerClient;

    // ---------- helpers ----------

    private PayBillRequest request(long walletId, String amount) {
        return new PayBillRequest(walletId, "MTN-AIRTIME", "08031234567", new BigDecimal(amount));
    }

    private BigDecimal balance(long walletId) {
        return walletRepository.findById(walletId).orElseThrow().getBalance();
    }

    private void billerAnswersOnPay(BillerOutcome outcome) {
        when(billerClient.pay(any())).thenReturn(new BillerResult(outcome, "test"));
    }

    private void billerAnswersOnCheck(BillerOutcome outcome) {
        when(billerClient.check(anyString())).thenReturn(new BillerResult(outcome, "test"));
    }

    // ---------- the tests ----------

    @Test
    void success_keepsTheDebit() {
        BigDecimal before = balance(WALLET);
        billerAnswersOnPay(BillerOutcome.SUCCESS);

        PaymentResponse result = paymentService.pay(request(WALLET, "100.00"));

        assertThat(result.status()).isEqualTo("SUCCESS");
        assertThat(balance(WALLET)).isEqualByComparingTo(before.subtract(new BigDecimal("100.00")));
    }

    @Test
    void failed_refundsOnce_andLedgerShowsDebitAndRefund() {
        BigDecimal before = balance(WALLET);
        billerAnswersOnPay(BillerOutcome.FAILED);

        PaymentResponse result = paymentService.pay(request(WALLET, "100.00"));

        assertThat(result.status()).isEqualTo("FAILED");
        assertThat(balance(WALLET)).isEqualByComparingTo(before);

        Payment payment = paymentRepository.findByRequestRef(result.requestRef()).orElseThrow();
        assertThat(ledgerEntryRepository.findByPaymentId(payment.getId()))
                .extracting(e -> e.getType())
                .containsExactlyInAnyOrder(LedgerType.DEBIT, LedgerType.REFUND);
    }

    @Test
    void biller5xxOrTimeout_isNotRefunded_andResolvesLater() {
        BigDecimal before = balance(WALLET);
        billerAnswersOnPay(BillerOutcome.UNKNOWN);   // what BillerClient returns for 5xx or timeout

        PaymentResponse result = paymentService.pay(request(WALLET, "100.00"));

        assertThat(result.status()).isEqualTo("PENDING");
        assertThat(balance(WALLET)).isEqualByComparingTo(before.subtract(new BigDecimal("100.00")));

        // later the biller tells us it was delivered
        billerAnswersOnCheck(BillerOutcome.SUCCESS);
        assertThat(paymentService.getPayment(result.requestRef()).status()).isEqualTo("SUCCESS");
        assertThat(balance(WALLET)).isEqualByComparingTo(before.subtract(new BigDecimal("100.00")));
    }

    @Test
    void duplicate409_isNotAnError_weAskForTheRealStatus() {
        billerAnswersOnPay(BillerOutcome.DUPLICATE);
        billerAnswersOnCheck(BillerOutcome.SUCCESS);

        PaymentResponse result = paymentService.pay(request(WALLET, "100.00"));

        assertThat(result.status()).isEqualTo("SUCCESS");
    }

    @Test
    void biller404_rightAfterPayment_isNotRefunded() {
        BigDecimal before = balance(WALLET);
        billerAnswersOnPay(BillerOutcome.PENDING);
        billerAnswersOnCheck(BillerOutcome.NOT_FOUND);

        PaymentResponse result = paymentService.pay(request(WALLET, "100.00"));
        PaymentResponse afterCheck = paymentService.getPayment(result.requestRef());

        assertThat(afterCheck.status()).isEqualTo("PENDING");
        assertThat(balance(WALLET)).isEqualByComparingTo(before.subtract(new BigDecimal("100.00")));
    }

    @Test
    void invalidRequestFromBiller_refunds() {
        BigDecimal before = balance(WALLET);
        billerAnswersOnPay(BillerOutcome.INVALID);

        PaymentResponse result = paymentService.pay(request(WALLET, "100.00"));

        assertThat(result.status()).isEqualTo("FAILED");
        assertThat(balance(WALLET)).isEqualByComparingTo(before);
    }

    @Test
    void refundCannotHappenTwice() {
        BigDecimal before = balance(WALLET);
        billerAnswersOnPay(BillerOutcome.PENDING);
        PaymentResponse result = paymentService.pay(request(WALLET, "100.00"));
        Payment payment = paymentRepository.findByRequestRef(result.requestRef()).orElseThrow();

        transService.markFailed(payment.getId(), "first");
        transService.markFailed(payment.getId(), "second");   // must do nothing

        assertThat(balance(WALLET)).isEqualByComparingTo(before);
    }

    @Test
    void successThenLateFailed_doesNotRefund() {
        BigDecimal before = balance(WALLET);
        billerAnswersOnPay(BillerOutcome.SUCCESS);
        PaymentResponse result = paymentService.pay(request(WALLET, "100.00"));
        Payment payment = paymentRepository.findByRequestRef(result.requestRef()).orElseThrow();

        transService.markFailed(payment.getId(), "late and wrong");

        assertThat(paymentRepository.findById(payment.getId()).orElseThrow().getStatus())
                .isEqualTo(PaymentStatus.SUCCESS);
        assertThat(balance(WALLET)).isEqualByComparingTo(before.subtract(new BigDecimal("100.00")));
    }

    @Test
    void insufficientFunds_movesNoMoney_andNeverCallsBiller() {
        // a separate wallet would be cleaner, but wallet 1 has plenty so ask for more than it holds
        BigDecimal tooMuch = balance(WALLET).add(new BigDecimal("1.00"));
        BigDecimal before = balance(WALLET);

        assertThatThrownBy(() -> paymentService.pay(request(WALLET, tooMuch.toPlainString())))
                .isInstanceOf(InsufficientFundsException.class);

        assertThat(balance(WALLET)).isEqualByComparingTo(before);
        verify(billerClient, never()).pay(any());
    }

    @Test
    void reconciler_settlesPendingPayments() {
        billerAnswersOnPay(BillerOutcome.UNKNOWN);
        PaymentResponse result = paymentService.pay(request(WALLET, "100.00"));
        assertThat(result.status()).isEqualTo("PENDING");

        billerAnswersOnCheck(BillerOutcome.SUCCESS);
        reconciler.reconcile();

        assertThat(paymentRepository.findByRequestRef(result.requestRef()).orElseThrow().getStatus())
                .isEqualTo(PaymentStatus.SUCCESS);
    }

    @Test
    void simultaneousPayments_cannotOverdrawTheWallet() throws Exception {
        // wallet 3 holds 500, five people try to spend 200 at once: only two can win
        billerAnswersOnPay(BillerOutcome.PENDING);
        int attempts = 5;
        ExecutorService pool = Executors.newFixedThreadPool(attempts);
        CountDownLatch startTogether = new CountDownLatch(1);
        AtomicInteger accepted = new AtomicInteger();
        AtomicInteger rejected = new AtomicInteger();

        List<Runnable> jobs = java.util.stream.IntStream.range(0, attempts).<Runnable>mapToObj(i -> () -> {
            try {
                startTogether.await();
                paymentService.pay(request(SMALL_WALLET, "200.00"));
                accepted.incrementAndGet();
            } catch (InsufficientFundsException e) {
                rejected.incrementAndGet();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }).toList();

        List<java.util.concurrent.Future<?>> futures = jobs.stream().map(pool::submit).collect(java.util.stream.Collectors.toList());
        startTogether.countDown();
        for (var f : futures) {
            f.get();
        }
        pool.shutdown();

        assertThat(accepted.get()).isEqualTo(2);
        assertThat(rejected.get()).isEqualTo(3);
        assertThat(balance(SMALL_WALLET)).isEqualByComparingTo("100.00");
    }
}
