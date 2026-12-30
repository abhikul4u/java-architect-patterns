package io.github.abhikul4u.patterns.trees.walk;

import io.github.abhikul4u.patterns.trees.model.Node;
import io.github.abhikul4u.patterns.trees.model.Terminal;

import java.util.ArrayDeque;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Spliterator;
import java.util.Spliterators;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

/**
 * Iterator: walk any tree without the caller knowing its shape, and without recursion.
 *
 * <p>Each walk keeps its own explicit stack or queue on the heap, so a tree 100,000 levels deep is
 * as safe as one 3 levels deep, where a recursive walk overflows the thread's stack. The walks are
 * lazy: children are expanded only when the walk reaches them, so a search that stops early never
 * touches the rest of the tree. The trees are immutable, so a walk can never see a half-made change.
 */
public final class Trees {

    private Trees() {
    }

    /** Pre-order, depth first: a node, then each of its subtrees left to right. */
    public static Iterator<Node> depthFirst(Node root) {
        return new Iterator<>() {
            private final ArrayDeque<Node> stack = new ArrayDeque<>(List.of(root));

            @Override
            public boolean hasNext() {
                return !stack.isEmpty();
            }

            @Override
            public Node next() {
                if (stack.isEmpty()) {
                    throw new NoSuchElementException();
                }
                Node node = stack.pop();
                List<? extends Node> children = node.children();
                for (int i = children.size() - 1; i >= 0; i--) {    // push right to left, so left comes out first
                    stack.push(children.get(i));
                }
                return node;
            }
        };
    }

    /** Level by level: the root, then all its children, then all grandchildren. */
    public static Iterator<Node> breadthFirst(Node root) {
        return new Iterator<>() {
            private final ArrayDeque<Node> queue = new ArrayDeque<>(List.of(root));

            @Override
            public boolean hasNext() {
                return !queue.isEmpty();
            }

            @Override
            public Node next() {
                if (queue.isEmpty()) {
                    throw new NoSuchElementException();
                }
                Node node = queue.poll();
                queue.addAll(node.children());
                return node;
            }
        };
    }

    /** The depth-first walk as a lazy, sequential stream. */
    public static Stream<Node> stream(Node root) {
        return StreamSupport.stream(
                Spliterators.spliteratorUnknownSize(depthFirst(root), Spliterator.ORDERED | Spliterator.NONNULL), false);
    }

    /** The total of a tree of any depth, with no recursion. */
    public static long settledPaise(Node root) {
        long total = 0;
        Iterator<Node> it = depthFirst(root);
        while (it.hasNext()) {
            if (it.next() instanceof Terminal t) {
                total = Math.addExact(total, t.settledPaise());
            }
        }
        return total;
    }
}
