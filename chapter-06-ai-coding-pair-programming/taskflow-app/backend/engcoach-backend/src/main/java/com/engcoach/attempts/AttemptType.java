package com.engcoach.attempts;

/** The kinds of attempt. The names are stored in the database and sent in the JSON, so they must not change. */
public enum AttemptType {
    PART_PRACTICE,
    MOCK_TEST,
    TEST,
    MISTAKE_PRACTICE;

    /** The type with exactly this name, or null when there is none (for example a lower-case spelling). */
    public static AttemptType parse(String name) {
        for (AttemptType type : values()) {
            if (type.name().equals(name)) {
                return type;
            }
        }
        return null;
    }
}
