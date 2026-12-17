package com.test.billafriquepaymentsystem.Models.enums;

public enum BillerOutcome {
    SUCCESS,     // delivered
    FAILED,      // biller definitively refused
    PENDING,     // still processing
    DUPLICATE,   // 409: biller already has this requestRef
    INVALID,     // 400: our request was rejected
    NOT_FOUND,   // GET returned 404 (not proof the biller missed it)
    UNKNOWN      // 5xx, timeout, network error or unreadable reply
}