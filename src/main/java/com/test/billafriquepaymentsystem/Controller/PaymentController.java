package com.test.billafriquepaymentsystem.Controller;

import com.test.billafriquepaymentsystem.Infrastructure.services.PaymentService;
import com.test.billafriquepaymentsystem.Models.request.PayBillRequest;
import com.test.billafriquepaymentsystem.utilities.ApiResponse;
import com.test.billafriquepaymentsystem.Models.response.PaymentResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    @PostMapping
    public ResponseEntity<ApiResponse<PaymentResponse>> pay(@Valid @RequestBody PayBillRequest request) {
        return respond(paymentService.pay(request));
    }

    @GetMapping("/{requestRef}")
    public ResponseEntity<ApiResponse<PaymentResponse>> status(@PathVariable String requestRef) {
        return respond(paymentService.getPayment(requestRef));
    }

    // PENDING -> 202, SUCCESS and FAILED -> 200. The payment's own status is in data.status.
    private ResponseEntity<ApiResponse<PaymentResponse>> respond(PaymentResponse payment) {
        return switch (payment.status()) {
            case "PENDING" -> ResponseEntity.status(202)
                    .body(ApiResponse.success(202, "Payment is being processed", payment));
            case "FAILED" -> ResponseEntity.status(200)
                    .body(ApiResponse.success(200, "Payment failed and wallet refunded", payment));
            default -> ResponseEntity.status(200)
                    .body(ApiResponse.success(200, "Payment successful", payment));
        };
    }
}
