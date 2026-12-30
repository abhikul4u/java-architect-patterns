package io.github.abhikul4u.patterns.wrapping.core;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a parameter whose value may appear in logs in full. Every other parameter is masked.
 *
 * <p>Masking is the default on purpose. If logging were opt-out instead (mark what is sensitive),
 * the first developer who adds a parameter and forgets the annotation leaks it. Opt-in fails closed:
 * forgetting {@code @LogSafe} only makes a log line less useful, never a privacy incident.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.PARAMETER)
public @interface LogSafe {
}
