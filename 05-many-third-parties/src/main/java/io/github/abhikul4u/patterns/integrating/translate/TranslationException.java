package io.github.abhikul4u.patterns.integrating.translate;

/** A partner message we can't turn into a canonical event. It goes to a parking queue, not the bin. */
public final class TranslationException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public TranslationException(String message) {
        super(message);
    }

    public TranslationException(String message, Throwable cause) {
        super(message, cause);
    }
}
