package com.cafe.reports;

import com.lowagie.text.*;
import com.lowagie.text.pdf.*;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Mise en page du rapport PDF, aux couleurs de l'application. */
final class ReportPdf {
    private static final Color PRIMARY = new Color(0xa9141a);
    private static final Color DARK = new Color(0x3b1a0b);
    private static final Color CREAM = new Color(0xfaf4e8);
    private static final Color LINE = new Color(0xe4d3bd);
    private static final Color MUTED = new Color(0x7d6a5e);
    private static final Color GOLD = new Color(0xe8ae1e);
    private static final Color PROFIT = new Color(0x2e7d32);

    private static final DateTimeFormatter LONG_DATE = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRANCE);
    private static final DateTimeFormatter SHORT_DATE = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.FRANCE);

    private ReportPdf() {
    }

    static byte[] render(ReportService.Summary summary, List<Map<String, Object>> daily,
                         List<Map<String, Object>> products, List<Map<String, Object>> consumption) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 36, 36, 36, 50);
        PdfWriter writer = PdfWriter.getInstance(document, out);
        writer.setPageEvent(new Footer());
        document.open();
        document.add(header(summary.from(), summary.to()));
        document.add(indicators(summary));
        // Sans activité, des tableaux de zéros n'apprennent rien : un message les remplace.
        List<Map<String, Object>> salesDays = daily.stream()
                .filter(row -> number(row.get("revenue")).signum() != 0).toList();
        if (salesDays.isEmpty() && products.isEmpty() && consumption.isEmpty()) {
            document.add(noActivity());
        } else {
            if (!salesDays.isEmpty()) {
                document.add(highlights(salesDays, daily.size(), products));
            }
            document.add(dailySales(salesDays, daily.size()));
            document.add(products(products));
            document.add(consumption(consumption));
        }
        document.close();
        return out.toByteArray();
    }

    private static PdfPTable header(LocalDate from, LocalDate to) {
        PdfPTable table = fullWidth(1);
        PdfPCell cell = new PdfPCell();
        cell.setBackgroundColor(PRIMARY);
        cell.setBorder(Rectangle.BOTTOM);
        cell.setBorderColor(GOLD);
        cell.setBorderWidth(4);
        cell.setPadding(18);
        cell.setPaddingTop(22);
        cell.setMinimumHeight(92);
        cell.setCellEvent(logo());
        cell.addElement(new Paragraph("Rapport d'activité", font(22, Font.BOLD, Color.WHITE)));
        cell.addElement(new Paragraph("Du " + LONG_DATE.format(from) + " au " + LONG_DATE.format(to),
                font(11, Font.NORMAL, CREAM)));
        table.addCell(cell);
        return table;
    }

    /** Dessine le logo à droite du bandeau, centré en hauteur. */
    private static PdfPCellEvent logo() {
        return (cell, position, canvases) -> {
            try {
                Image image = Image.getInstance(ReportLogo.PNG);
                image.scaleToFit(72, 72);
                image.setAbsolutePosition(position.getRight() - image.getScaledWidth() - 16,
                        position.getBottom() + (position.getHeight() - image.getScaledHeight()) / 2);
                canvases[PdfPTable.TEXTCANVAS].addImage(image);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        };
    }

    /** Six cartes, sur deux rangées de trois. */
    private static PdfPTable indicators(ReportService.Summary s) {
        PdfPTable grid = fullWidth(3);
        grid.setSpacingBefore(12);
        grid.addCell(card("Chiffre d'affaires", money(s.revenue()), PRIMARY));
        grid.addCell(card("Commandes payées", String.valueOf(s.orders()), DARK));
        grid.addCell(card("Panier moyen", money(s.averageBasket()), DARK));
        grid.addCell(card("Dépenses", money(s.expenses()), DARK));
        grid.addCell(card("Coût des produits vendus", money(s.costOfGoods()), DARK));
        grid.addCell(card("Bénéfice estimé", money(s.estimatedProfit()),
                s.estimatedProfit().signum() < 0 ? PRIMARY : PROFIT));
        return grid;
    }

    private static PdfPCell card(String name, String value, Color valueColor) {
        PdfPCell cell = new PdfPCell();
        cell.setBackgroundColor(CREAM);
        // Une bordure blanche épaisse sépare les cartes.
        cell.setBorderColor(Color.WHITE);
        cell.setBorderWidth(3);
        cell.setPadding(10);
        cell.setPaddingTop(6);
        cell.addElement(new Paragraph(name, font(9, Font.NORMAL, MUTED)));
        cell.addElement(new Paragraph(value, font(15, Font.BOLD, valueColor)));
        return cell;
    }

    private static PdfPTable noActivity() {
        PdfPTable table = fullWidth(1);
        table.setSpacingBefore(24);
        PdfPCell cell = new PdfPCell();
        cell.setBorderColor(LINE);
        cell.setPadding(26);
        cell.setPaddingTop(18);
        Paragraph title = new Paragraph("Aucune activité sur cette période", font(14, Font.BOLD, PRIMARY));
        title.setAlignment(Element.ALIGN_CENTER);
        Paragraph hint = new Paragraph("Aucune vente ni consommation de stock n'a été enregistrée. "
                + "Choisissez d'autres dates dans l'écran Rapports.", font(10, Font.NORMAL, MUTED));
        hint.setAlignment(Element.ALIGN_CENTER);
        hint.setSpacingBefore(6);
        cell.addElement(title);
        cell.addElement(hint);
        table.addCell(cell);
        return table;
    }

    /** L'essentiel en quelques phrases, avant les tableaux détaillés. */
    private static PdfPTable highlights(List<Map<String, Object>> salesDays, int periodDays,
                                        List<Map<String, Object>> products) {
        PdfPTable table = section("Points clés", new float[]{3, 7}, new String[0], 2);
        Map<String, Object> best = salesDays.stream()
                .max((x, y) -> number(x.get("revenue")).compareTo(number(y.get("revenue")))).orElseThrow();
        BigDecimal average = total(salesDays, "revenue")
                .divide(BigDecimal.valueOf(salesDays.size()), 2, RoundingMode.HALF_UP);
        int row = 0;
        row = highlight(table, row, "Meilleur jour",
                day(best) + " : " + money(number(best.get("revenue"))));
        row = highlight(table, row, "Moyenne par jour de vente", money(average));
        row = highlight(table, row, "Jours avec ventes", salesDays.size() + " sur " + periodDays);
        if (!products.isEmpty()) {
            Map<String, Object> top = products.get(0);
            highlight(table, row, "Produit le plus vendu",
                    top.get("name") + " (" + quantity(top.get("quantity")) + " vendus)");
        }
        return table;
    }

    private static int highlight(PdfPTable table, int row, String name, String value) {
        table.addCell(body(name, Element.ALIGN_LEFT, row));
        table.addCell(body(value, Element.ALIGN_LEFT, row));
        return row + 1;
    }

    private static PdfPTable dailySales(List<Map<String, Object>> rows, int periodDays) {
        PdfPTable table = section("Ventes par jour", new float[]{3, 2, 5},
                new String[]{"Jour", "Chiffre d'affaires", ""}, 1);
        double max = rows.stream().mapToDouble(row -> number(row.get("revenue")).doubleValue()).max().orElse(0);
        for (int i = 0; i < rows.size(); i++) {
            BigDecimal revenue = number(rows.get(i).get("revenue"));
            table.addCell(body(day(rows.get(i)), Element.ALIGN_LEFT, i));
            table.addCell(body(money(revenue), Element.ALIGN_RIGHT, i));
            PdfPCell bar = body("", Element.ALIGN_LEFT, i);
            if (max > 0 && revenue.signum() > 0) {
                bar.setCellEvent(bar((float) (revenue.doubleValue() / max)));
            }
            table.addCell(bar);
        }
        if (rows.isEmpty()) {
            table.addCell(empty("Aucun encaissement sur cette période", 3));
        } else {
            table.addCell(totalCell("Total", Element.ALIGN_LEFT, 1));
            table.addCell(totalCell(money(total(rows, "revenue")), Element.ALIGN_RIGHT, 1));
            int hidden = periodDays - rows.size();
            table.addCell(totalCell(hidden == 0 ? "" : hidden + (hidden == 1 ? " jour sans vente non affiché"
                    : " jours sans vente non affichés"), Element.ALIGN_RIGHT, 1));
        }
        return table;
    }

    private static String day(Map<String, Object> row) {
        return SHORT_DATE.format(LocalDate.parse(String.valueOf(row.get("day"))));
    }

    private static BigDecimal total(List<Map<String, Object>> rows, String key) {
        return rows.stream().map(row -> number(row.get(key))).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static PdfPCell totalCell(String text, int alignment, int columns) {
        PdfPCell cell = body(text, alignment, 0);
        cell.setPhrase(new Phrase(text, font(9, Font.BOLD, PRIMARY)));
        cell.setColspan(columns);
        cell.setBorderColor(PRIMARY);
        return cell;
    }

    private static PdfPCellEvent bar(float ratio) {
        return (cell, position, canvases) -> {
            PdfContentByte canvas = canvases[PdfPTable.BACKGROUNDCANVAS];
            canvas.saveState();
            canvas.setColorFill(PRIMARY);
            canvas.rectangle(position.getLeft() + 12, position.getBottom() + 5,
                    (position.getWidth() - 20) * ratio, position.getHeight() - 10);
            canvas.fill();
            canvas.restoreState();
        };
    }

    private static PdfPTable products(List<Map<String, Object>> rows) {
        PdfPTable table = section("Produits les plus vendus", new float[]{4, 3, 1.5f, 2},
                new String[]{"Produit", "Catégorie", "Quantité", "Montant"}, 2);
        for (int i = 0; i < rows.size(); i++) {
            Map<String, Object> row = rows.get(i);
            table.addCell(body(String.valueOf(row.get("name")), Element.ALIGN_LEFT, i));
            table.addCell(body(String.valueOf(row.get("category")), Element.ALIGN_LEFT, i));
            table.addCell(body(quantity(row.get("quantity")), Element.ALIGN_RIGHT, i));
            table.addCell(body(money(number(row.get("amount"))), Element.ALIGN_RIGHT, i));
        }
        if (rows.isEmpty()) {
            table.addCell(empty("Aucune vente sur cette période", 4));
        } else {
            table.addCell(totalCell("Total", Element.ALIGN_LEFT, 2));
            table.addCell(totalCell(quantity(total(rows, "quantity")), Element.ALIGN_RIGHT, 1));
            table.addCell(totalCell(money(total(rows, "amount")), Element.ALIGN_RIGHT, 1));
        }
        return table;
    }

    private static PdfPTable consumption(List<Map<String, Object>> rows) {
        PdfPTable table = section("Consommation des ingrédients", new float[]{6, 2, 2},
                new String[]{"Ingrédient", "Unité", "Quantité"}, 2);
        for (int i = 0; i < rows.size(); i++) {
            Map<String, Object> row = rows.get(i);
            table.addCell(body(String.valueOf(row.get("name")), Element.ALIGN_LEFT, i));
            table.addCell(body(String.valueOf(row.get("unit")), Element.ALIGN_LEFT, i));
            table.addCell(body(quantity(row.get("quantity")), Element.ALIGN_RIGHT, i));
        }
        if (rows.isEmpty()) {
            table.addCell(empty("Aucune consommation sur cette période", 3));
        }
        return table;
    }

    /**
     * Le titre fait partie du tableau : il ne reste jamais seul en bas de page et il est répété
     * avec les en-têtes sur la page suivante. Les colonnes à partir de {@code firstNumeric} sont
     * alignées à droite.
     */
    private static PdfPTable section(String title, float[] widths, String[] headers, int firstNumeric) {
        PdfPTable table = fullWidth(widths.length);
        table.setWidths(widths);
        table.setSpacingBefore(18);
        PdfPCell heading = new PdfPCell(new Phrase(title, font(13, Font.BOLD, PRIMARY)));
        heading.setColspan(widths.length);
        heading.setBorder(Rectangle.NO_BORDER);
        heading.setPaddingLeft(0);
        heading.setPaddingBottom(7);
        table.addCell(heading);
        for (int c = 0; c < headers.length; c++) {
            PdfPCell cell = new PdfPCell(new Phrase(headers[c], font(9, Font.BOLD, Color.WHITE)));
            cell.setBackgroundColor(PRIMARY);
            cell.setBorder(Rectangle.NO_BORDER);
            cell.setPadding(6);
            cell.setHorizontalAlignment(c >= firstNumeric ? Element.ALIGN_RIGHT : Element.ALIGN_LEFT);
            table.addCell(cell);
        }
        table.setHeaderRows(headers.length == 0 ? 1 : 2);
        return table;
    }

    private static PdfPCell body(String text, int alignment, int row) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font(9, Font.NORMAL, DARK)));
        cell.setBorder(Rectangle.BOTTOM);
        cell.setBorderColor(LINE);
        cell.setPadding(5);
        cell.setHorizontalAlignment(alignment);
        if (row % 2 == 1) {
            cell.setBackgroundColor(CREAM);
        }
        return cell;
    }

    private static PdfPCell empty(String text, int columns) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font(9, Font.ITALIC, MUTED)));
        cell.setColspan(columns);
        cell.setBorder(Rectangle.BOTTOM);
        cell.setBorderColor(LINE);
        cell.setPadding(10);
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        return cell;
    }

    private static PdfPTable fullWidth(int columns) {
        PdfPTable table = new PdfPTable(columns);
        table.setWidthPercentage(100);
        return table;
    }

    private static Font font(float size, int style, Color color) {
        return FontFactory.getFont(FontFactory.HELVETICA, size, style, color);
    }

    static BigDecimal number(Object value) {
        return value == null ? BigDecimal.ZERO : new BigDecimal(value.toString());
    }

    private static String money(BigDecimal value) {
        return format("#,##0.00", value.setScale(2, RoundingMode.HALF_UP)) + " MAD";
    }

    private static String quantity(Object value) {
        return format("#,##0.###", number(value));
    }

    private static String format(String pattern, BigDecimal value) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.FRANCE);
        // L'espace fine du français n'existe pas dans la police Helvetica du PDF.
        symbols.setGroupingSeparator('\u00A0');
        return new DecimalFormat(pattern, symbols).format(value);
    }

    private static final class Footer extends PdfPageEventHelper {
        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            PdfContentByte canvas = writer.getDirectContent();
            ColumnText.showTextAligned(canvas, Element.ALIGN_LEFT,
                    new Phrase("Gestion du café", font(8, Font.NORMAL, MUTED)), document.left(), 26, 0);
            ColumnText.showTextAligned(canvas, Element.ALIGN_RIGHT,
                    new Phrase("Page " + writer.getPageNumber(), font(8, Font.NORMAL, MUTED)), document.right(), 26, 0);
        }
    }
}
