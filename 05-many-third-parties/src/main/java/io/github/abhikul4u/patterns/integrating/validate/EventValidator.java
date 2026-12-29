package io.github.abhikul4u.patterns.integrating.validate;

import io.github.abhikul4u.patterns.integrating.canonical.ShipmentEvent;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.hibernate.validator.messageinterpolation.ParameterMessageInterpolator;

import java.time.Clock;
import java.util.Comparator;
import java.util.List;

/**
 * The validation gate after translation: every canonical event is checked against its constraints
 * before it may reach the domain.
 *
 * <p>The {@link Validator} is built once and shared: it is thread-safe and building it is expensive.
 * In a Spring application, inject the auto-configured {@code jakarta.validation.Validator} instead.
 * We use {@link ParameterMessageInterpolator} so the example needs no Expression Language library.
 */
public final class EventValidator implements AutoCloseable {

    private final ValidatorFactory factory;
    private final Validator validator;

    public EventValidator(Clock clock) {
        this.factory = Validation.byDefaultProvider().configure()
                .messageInterpolator(new ParameterMessageInterpolator())
                .clockProvider(() -> clock)                // what @PlausibleEventTime calls "now"
                .buildValidatorFactory();
        this.validator = factory.getValidator();
    }

    /** Returns readable problems, sorted for stable messages; empty means the event may pass. */
    public List<String> problems(ShipmentEvent event) {
        return validator.validate(event).stream()
                .sorted(Comparator.comparing((ConstraintViolation<ShipmentEvent> v) -> v.getPropertyPath().toString()))
                .map(v -> v.getPropertyPath() + " " + v.getMessage())
                .toList();
    }

    @Override
    public void close() {
        factory.close();
    }
}
