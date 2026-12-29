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
import java.util.regex.Pattern;

/**
 * Custom Bean Validation constraint: a courier tracking number as we store it, after correction.
 * 4 to 30 characters, upper-case letters, digits and hyphens. Anything else (spaces, markup,
 * a whole address pasted into the field) is a partner mistake we don't let in.
 *
 * <p>In Spring the same annotation works unchanged with {@code @Validated} and the auto-configured
 * {@code LocalValidatorFactoryBean}; here we use the plain Jakarta API so the example needs no container.
 */
@Documented
@Constraint(validatedBy = TrackingId.Validator.class)
@Target({ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER, ElementType.ANNOTATION_TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface TrackingId {

    String message() default "is not a valid tracking number";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    /** Validators are created once and shared, so keep them stateless and precompile the pattern. */
    final class Validator implements ConstraintValidator<TrackingId, String> {

        private static final Pattern VALID = Pattern.compile("[A-Z0-9-]{4,30}");

        @Override
        public boolean isValid(String value, ConstraintValidatorContext context) {
            return value == null || VALID.matcher(value).matches();   // null is @NotNull's job
        }
    }
}
