package com.cafe.desktop.services;

/** Le serveur n'a pas répondu : l'appelant peut basculer en mode hors ligne. */
public class OfflineException extends RuntimeException {
    public OfflineException(Throwable cause) {
        super("Serveur injoignable", cause);
    }
}
