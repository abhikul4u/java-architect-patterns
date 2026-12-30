package io.github.abhikul4u.patterns.wrapping.intercept;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import jakarta.validation.executable.ExecutableValidator;
import org.hibernate.validator.messageinterpolation.ParameterMessageInterpolator;

import java.util.Set;

/**
 * Method validation as an interceptor: checks the constraints declared on the interface's
 * parameters before the call reaches the implementation.
 *
 * <p>This is what Spring does for a bean marked {@code @Validated}: its
 * {@code MethodValidationPostProcessor} wraps the bean in a proxy with an interceptor like this.
 * Which also means Spring's method validation is skipped on self-invocation, like any other advice.
 */
public final class ValidationInterceptor implements Interceptor, AutoCloseable {

    private final ValidatorFactory factory = Validation.byDefaultProvider().configure()
            .messageInterpolator(new ParameterMessageInterpolator())
            .buildValidatorFactory();
    private final ExecutableValidator validator = factory.getValidator().forExecutables();

    @Override
    public Object intercept(Invocation invocation) throws Throwable {
        Set<ConstraintViolation<Object>> violations =
                validator.validateParameters(invocation.target(), invocation.method(), invocation.args());
        if (!violations.isEmpty()) {
            throw new ConstraintViolationException(violations);    // the implementation is never called
        }
        return invocation.proceed();
    }

    @Override
    public void close() {
        factory.close();
    }
}
