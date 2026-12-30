package io.github.abhikul4u.patterns.trees.build;

/**
 * One row of the {@code merchant_node} table: the adjacency list a relational database stores a
 * tree in. {@code parentId} is null only for the root. Rows arrive in any order.
 */
public record NodeRow(String id, String parentId, Kind kind, String name, String city,
                      long settledPaise, int payments, boolean active) {

    public enum Kind { GROUP, STORE, TERMINAL }

    public static NodeRow group(String id, String parentId, String name) {
        return new NodeRow(id, parentId, Kind.GROUP, name, null, 0, 0, false);
    }

    public static NodeRow store(String id, String parentId, String name, String city) {
        return new NodeRow(id, parentId, Kind.STORE, name, city, 0, 0, false);
    }

    public static NodeRow terminal(String id, String parentId, String name, long settledPaise, int payments, boolean active) {
        return new NodeRow(id, parentId, Kind.TERMINAL, name, null, settledPaise, payments, active);
    }
}
