package com.engcoach.common;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * The text may take at most {@code max} bytes in UTF-8. Used for passwords: BCrypt only reads the first 72 bytes,
 * so a longer password would be accepted but silently cut (finding E6, decision ND3). A null value is valid here;
 * {@code @NotBlank} decides whether the field is required.
 */
@Documented
@Constraint(validatedBy = Utf8MaxBytesValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface Utf8MaxBytes {

    String message() default "must be at most {max} bytes";

    int max();

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
