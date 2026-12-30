package io.github.abhikul4u.patterns.trees.model;

/** A node that can have children: a group or a store. Terminals are leaves and can't be branches. */
public sealed interface Branch extends Node permits Group, Store {
}
