package io.github.abhikul4u.patterns.trees.model;

/**
 * Classic Visitor: one method per node type. The node picks the method ({@code accept}), the
 * visitor holds the operation. Before Java 21 this was the way to add operations to a fixed set of
 * types without editing them, and to have the compiler flag a forgotten type.
 *
 * <p>With sealed types and pattern matching for {@code switch}, the compiler does that check for
 * you without any {@code accept} methods. Compare {@code ops.FeeVisitor} and {@code ops.Fees}.
 */
public interface NodeVisitor<R> {

    R visitGroup(Group group);

    R visitStore(Store store);

    R visitTerminal(Terminal terminal);
}
