package com.engcoach.common;

/**
 * Thrown when a request references a Test id that does not exist or is not published.
 * Maps to 404 via GlobalExceptionHandler. Not to be confused with AttemptNotFoundException.
 */
public class TestNotFoundException extends RuntimeException {

    public TestNotFoundException() {
        super("Test not found.");
    }
}
