package io.github.abhikul4u.patterns.wrapping.intercept;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.List;

/**
 * One method call at one position in the interceptor chain.
 *
 * <p>Immutable: {@link #proceed()} hands the next interceptor a new {@code Invocation} one step
 * further along, instead of moving a shared counter. So an interceptor may call {@code proceed()}
 * more than once (a retry, post 23) and every interceptor after it runs again each time. With a
 * mutable index, the second call would jump straight to the target and silently skip them.
 */
public final class Invocation {

    private final Object target;
    private final Method method;
    private final Object[] args;
    private final List<Interceptor> chain;
    private final int position;

    Invocation(Object target, Method method, Object[] args, List<Interceptor> chain) {
        this(target, method, args == null ? new Object[0] : args, chain, 0);
    }

    private Invocation(Object target, Method method, Object[] args, List<Interceptor> chain, int position) {
        this.target = target;
        this.method = method;
        this.args = args;
        this.chain = chain;
        this.position = position;
    }

    public Method method() {
        return method;
    }

    /** The call's arguments. Interceptors must treat them as read-only. */
    public Object[] args() {
        return args;
    }

    public Object target() {
        return target;
    }

    /** Runs the next interceptor, or the real method when none are left. Safe to call more than once. */
    public Object proceed() throws Throwable {
        if (position < chain.size()) {
            return chain.get(position).intercept(new Invocation(target, method, args, chain, position + 1));
        }
        try {
            return method.invoke(target, args);
        } catch (InvocationTargetException e) {
            // Unwrap, or callers would see InvocationTargetException instead of the real failure,
            // and the proxy would turn checked exceptions into UndeclaredThrowableException.
            throw e.getCause();
        }
    }
}
