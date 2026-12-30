package io.github.abhikul4u.patterns.wrapping.intercept;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.List;

/** One method call travelling through the interceptor chain. Not thread-safe: one per call. */
public final class Invocation {

    private final Object target;
    private final Method method;
    private final Object[] args;
    private final List<Interceptor> chain;
    private int next;

    Invocation(Object target, Method method, Object[] args, List<Interceptor> chain) {
        this.target = target;
        this.method = method;
        this.args = args == null ? new Object[0] : args;
        this.chain = chain;
    }

    public Method method() {
        return method;
    }

    public Object[] args() {
        return args;
    }

    public Object target() {
        return target;
    }

    /** Runs the next interceptor, or the real method when none are left. */
    public Object proceed() throws Throwable {
        if (next < chain.size()) {
            return chain.get(next++).intercept(this);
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
