package com.cafe.desktop;

/** Point d'entrée de l'exécutable : JavaFX sur le classpath refuse un main situé dans une classe Application. */
public final class Launcher {
    public static void main(String[] args) {
        CafeDesktop.main(args);
    }
}
