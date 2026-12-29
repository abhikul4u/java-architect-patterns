package io.github.abhikul4u.patterns.integrating.canonical;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.time.Duration;
import java.time.Instant;

/**
 * Custom constraint: the event time must be believable. Not before {@link #notBefore()} (catches
 * seconds read as milliseconds, which lands in January 1970), and not more than
 * {@link #maxFutureSeconds()} ahead of our clock (catches a wrong time zone or a broken partner clock).
 *
 * <p>The validator reads "now" from Bean Validation's {@code ClockProvider}, so tests can fix the clock.
 * The standard {@code @PastOrPresent} has no tolerance attribute. Hibernate Validator's
 * {@code hibernate.validator.temporal_validation_tolerance} exists, but applies to every temporal
 * constraint in the application; this one is per field and also has a lower bound.
 */
@Documented
@Constraint(validatedBy = PlausibleEventTime.Validator.class)
@Target({ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER, ElementType.ANNOTATION_TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface PlausibleEventTime {

    String message() default "is not a plausible event time";

    String notBefore() default "2020-01-01T00:00:00Z";

    long maxFutureSeconds() default 600;

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    final class Validator implements ConstraintValidator<PlausibleEventTime, Instant> {

        private Instant notBefore;
        private Duration maxFuture;

        @Override
        public void initialize(PlausibleEventTime annotation) {
            notBefore = Instant.parse(annotation.notBefore());
            maxFuture = Duration.ofSeconds(annotation.maxFutureSeconds());
        }

        @Override
        public boolean isValid(Instant value, ConstraintValidatorContext context) {
            if (value == null) {
                return true;
            }
            Instant now = context.getClockProvider().getClock().instant();
            return !value.isBefore(notBefore) && !value.isAfter(now.plus(maxFuture));
        }
    }
}
