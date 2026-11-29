package com.engcoach.common;

/**
 * Thrown when a graded result is requested for an attempt that has not been submitted yet.
 * Maps to 409 via GlobalExceptionHandler.
 */
public class AttemptNotSubmittedException extends RuntimeException {

    public AttemptNotSubmittedException() {
        super("The attempt has not been submitted yet.");
    }
}
