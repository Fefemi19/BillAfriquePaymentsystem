package com.test.billafriquepaymentsystem.utilities;

public record ApiResponse<T>(String status, int statusCode, String message, T data) {

    public static final String SUCCESS = "SUCCESS";
    public static final String FAILED = "FAILED";

    public static <T> ApiResponse<T> success(int statusCode, String message, T data) {
        return new ApiResponse<>(SUCCESS, statusCode, message, data);
    }

    public static <T> ApiResponse<T> failed(int statusCode, String message) {
        return new ApiResponse<>(FAILED, statusCode, message, null);
    }

}
