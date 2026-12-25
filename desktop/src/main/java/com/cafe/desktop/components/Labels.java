package com.cafe.desktop.components;

import java.util.Map;

/** Traduction des valeurs de l'API affichées telles quelles. */
public final class Labels {
    private static final Map<String, String> FRENCH = Map.ofEntries(
            Map.entry("PENDING", "En attente"), Map.entry("PREPARING", "En préparation"),
            Map.entry("READY", "Prête"), Map.entry("SERVED", "Servie"), Map.entry("COMPLETED", "Terminée"),
            Map.entry("ORDERED", "Commandé"), Map.entry("RECEIVED", "Reçu"), Map.entry("CANCELLED", "Annulé"),
            Map.entry("AVAILABLE", "Disponible"), Map.entry("OCCUPIED", "Occupée"),
            Map.entry("RESERVED", "Réservée"), Map.entry("CASH", "Espèces"), Map.entry("CARD", "Carte"), Map.entry("MOBILE", "Mobile"),
            Map.entry("OTHER", "Autre"), Map.entry("true", "Oui"), Map.entry("false", "Non"));

    private Labels() {
    }

    public static String of(String value) {
        return FRENCH.getOrDefault(value, value);
    }
}
