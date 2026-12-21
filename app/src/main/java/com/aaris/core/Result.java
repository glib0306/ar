package com.aaris.core;

/**
 * Standardized result object returned by every AARIS service (SRS section 14).
 * A result either carries data or a user-readable error message, never both.
 */
public final class Result<T> {
    public final T data;
    public final String error;

    private Result(T data, String error) {
        this.data = data;
        this.error = error;
    }

    public static <T> Result<T> ok(T data) {
        return new Result<>(data, null);
    }

    public static <T> Result<T> fail(String error) {
        return new Result<>(null, error == null ? "Unknown error" : error);
    }

    public boolean isOk() {
        return error == null;
    }
}
