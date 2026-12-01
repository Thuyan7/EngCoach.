package com.engcoach.attempts;

/** The state of an attempt. The names are stored in the database and sent in the JSON, so they must not change. */
public enum AttemptStatus {
    IN_PROGRESS,
    SUBMITTED
}
