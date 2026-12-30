package io.github.abhikul4u.patterns.wrapping.core;

/** Thrown by the protection proxy. Callers see the same message whether the data exists or not. */
public final class AccessDeniedException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public AccessDeniedException(String message) {
        super(message);
    }
}
