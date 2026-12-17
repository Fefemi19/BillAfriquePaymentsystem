package com.test.billafriquepaymentsystem.Config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "biller")
public record BillerProperties(String baseUrl, int connectTimeoutMs, int readTimeoutMs) {
}
