package io.github.abhikul4u.patterns.wrapping.intercept;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.List;

/**
 * Builds a JDK dynamic proxy that runs a chain of interceptors around every call to an interface.
 *
 * <p>Write logging, validation or timing once and apply it to any interface, instead of writing
 * one hand-made decorator per interface. Three details that hand-rolled versions often get wrong:
 * <ul>
 *   <li>{@code equals}, {@code hashCode} and {@code toString} also arrive at the handler. We answer
 *       them here, so a proxy works in a {@code HashSet} and in a debugger.</li>
 *   <li>Default methods run through {@link InvocationHandler#invokeDefault} (Java 16+). Their own
 *       calls to abstract methods go back through the proxy and are intercepted.</li>
 *   <li>Exceptions from the target are unwrapped (see {@link Invocation#proceed()}).</li>
 * </ul>
 * JDK proxies work only for interfaces. For classes, Spring and Mockito generate a subclass
 * (CGLIB or Byte Buddy), which cannot override final methods or wrap final classes such as records.
 */
public final class Interceptors {

    private Interceptors() {
    }

    public static <T> T wrap(Class<T> type, T target, List<Interceptor> chain) {
        if (!type.isInterface()) {
            throw new IllegalArgumentException(type + " is not an interface; JDK proxies need one");
        }
        List<Interceptor> interceptors = List.copyOf(chain);
        InvocationHandler handler = (proxy, method, args) -> {
            if (method.getDeclaringClass() == Object.class) {
                return switch (method.getName()) {
                    case "equals" -> proxy == args[0];
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "toString" -> "Intercepted(" + target + ")";
                    default -> method.invoke(target, args);
                };
            }
            if (method.isDefault()) {
                return InvocationHandler.invokeDefault(proxy, method, args);
            }
            return new Invocation(target, method, args, interceptors).proceed();
        };
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, handler));
    }
}
