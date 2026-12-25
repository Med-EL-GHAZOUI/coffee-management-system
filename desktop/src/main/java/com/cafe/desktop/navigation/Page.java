package com.cafe.desktop.navigation;

import javafx.scene.Node;

import java.util.function.Supplier;

/** Entrée du menu latéral ; {@code permission} nul : visible par tous. */
public record Page(String title, String permission, Supplier<Node> view) {
}
