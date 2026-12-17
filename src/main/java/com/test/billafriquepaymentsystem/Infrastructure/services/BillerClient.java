package com.test.billafriquepaymentsystem.Infrastructure.services;

import com.test.billafriquepaymentsystem.Models.enums.BillerOutcome;
import com.test.billafriquepaymentsystem.Models.request.BillerPayRequest;
import com.test.billafriquepaymentsystem.Models.response.BillerResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClient.RequestHeadersSpec.ConvertibleClientHttpResponse;

import java.io.IOException;

@Slf4j
@Component
@RequiredArgsConstructor
public class BillerClient {

    private final RestClient billerRestClient;

    /** Sends the payment. Never throws. */
    public BillerResult pay(BillerPayRequest request) {
        try {
            return billerRestClient.post()
                    .uri("/v1/payments")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .exchange((req, res) -> toResult(res));
        } catch (Exception e) {
            log.warn("Biller pay call failed for {}: {}", request.requestRef(), e.toString());
            return new BillerResult(BillerOutcome.UNKNOWN, "Biller unreachable or timed out");
        }
    }

    /** Asks the biller for the current status. Never throws. */
    public BillerResult check(String requestRef) {
        try {
            return billerRestClient.get()
                    .uri("/v1/payments/{ref}", requestRef)
                    .exchange((req, res) -> toResult(res));
        } catch (Exception e) {
            log.warn("Biller status call failed for {}: {}", requestRef, e.toString());
            return new BillerResult(BillerOutcome.UNKNOWN, "Biller unreachable or timed out");
        }
    }

    private BillerResult toResult(ConvertibleClientHttpResponse res) throws IOException {
        int code = res.getStatusCode().value();

        if (code == 200) {
            BillerResponse body = res.bodyTo(BillerResponse.class);
            if (body == null || body.status() == null) {
                return new BillerResult(BillerOutcome.UNKNOWN, "Empty reply from biller");
            }
            return new BillerResult(fromStatus(body.status()), body.message());
        }
        if (code == 400) {
            return new BillerResult(BillerOutcome.INVALID, "Biller rejected the request");
        }
        if (code == 404) {
            return new BillerResult(BillerOutcome.NOT_FOUND, "Biller has no record yet");
        }
        if (code == 409) {
            return new BillerResult(BillerOutcome.DUPLICATE, "Biller already has this payment");
        }
        return new BillerResult(BillerOutcome.UNKNOWN, "Biller returned HTTP " + code);
    }

    private BillerOutcome fromStatus(String status) {
        return switch (status) {
            case "SUCCESS" -> BillerOutcome.SUCCESS;
            case "FAILED" -> BillerOutcome.FAILED;
            case "PENDING" -> BillerOutcome.PENDING;
            default -> BillerOutcome.UNKNOWN;   // anything unrecognised is never treated as failed
        };
    }
}
