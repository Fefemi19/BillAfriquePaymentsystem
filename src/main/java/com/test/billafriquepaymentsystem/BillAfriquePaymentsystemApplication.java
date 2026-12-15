package com.test.billafriquepaymentsystem;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class BillAfriquePaymentsystemApplication {

    public static void main(String[] args) {
        SpringApplication.run(BillAfriquePaymentsystemApplication.class, args);
    }

    @Bean
    CommandLineRunner startupMessage() {
        return args ->
                System.out.println("[[[Service up and running]]]");
    }
}