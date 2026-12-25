package com.cafe.reports;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Objects;

/** Logo de l'application, repris en tête des rapports PDF et Excel. */
final class ReportLogo {
    static final byte[] PNG = load();

    private ReportLogo() {
    }

    private static byte[] load() {
        try (InputStream in = Objects.requireNonNull(ReportLogo.class.getResourceAsStream("/reports/logo.png"))) {
            return in.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
