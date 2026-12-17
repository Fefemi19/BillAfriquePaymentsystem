package com.test.billafriquepaymentsystem.Infrastructure.services;

import com.test.billafriquepaymentsystem.Models.enums.BillerOutcome;

public record BillerResult(BillerOutcome outcome, String message) {
}
