package io.github.abhikul4u.patterns.wrapping.intercept;

/**
 * One step in a chain around a method call. Call {@link Invocation#proceed()} to continue, or
 * return or throw without calling it to stop the chain (for example, a failed access check).
 * The AOP Alliance {@code MethodInterceptor} that Spring AOP uses, and Jakarta's
 * {@code @AroundInvoke}, have the same shape.
 */
@FunctionalInterface
public interface Interceptor {

    Object intercept(Invocation invocation) throws Throwable;
}
