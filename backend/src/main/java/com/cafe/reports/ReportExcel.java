package com.cafe.reports;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.util.Units;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Classeur Excel du rapport : mêmes couleurs et même contenu que le PDF. Les montants et les dates
 * restent de vraies valeurs, pour pouvoir trier, filtrer et recalculer.
 */
final class ReportExcel {
    private static final int PRIMARY = 0xa9141a;
    private static final int DARK = 0x3b1a0b;
    private static final int CREAM = 0xfaf4e8;
    private static final int LINE = 0xe4d3bd;
    private static final int MUTED = 0x7d6a5e;
    private static final int GOLD = 0xe8ae1e;
    private static final int PROFIT = 0x2e7d32;
    private static final int WHITE = 0xffffff;

    private static final String MONEY = "#,##0.00 \"MAD\"";
    private static final String QUANTITY = "#,##0.###";
    private static final String COUNT = "#,##0";
    private static final String DATE = "ddd d mmm yyyy";
    private static final String TEXT = "General";

    private static final DateTimeFormatter LONG_DATE = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRANCE);

    /** Ligne (base 0) des en-têtes de colonnes des feuilles de détail. */
    private static final int HEADER_ROW = 2;

    private final XSSFWorkbook book = new XSSFWorkbook();
    /** Un classeur limite le nombre de styles : chacun n'est créé qu'une fois. */
    private final Map<Look, XSSFCellStyle> styles = new HashMap<>();

    private record Look(int color, int size, boolean bold, Integer fill, String format,
                        HorizontalAlignment align, Integer bottomLine, boolean card) {
        static Look text(int color) {
            return new Look(color, 10, false, null, TEXT, HorizontalAlignment.LEFT, null, false);
        }

        Look size(int points) {
            return new Look(color, points, bold, fill, format, align, bottomLine, card);
        }

        Look strong() {
            return new Look(color, size, true, fill, format, align, bottomLine, card);
        }

        Look on(Integer background) {
            return new Look(color, size, bold, background, format, align, bottomLine, card);
        }

        Look as(String pattern) {
            return new Look(color, size, bold, fill, pattern, align, bottomLine, card);
        }

        Look aligned(HorizontalAlignment alignment) {
            return new Look(color, size, bold, fill, format, alignment, bottomLine, card);
        }

        Look underlined(int lineColor) {
            return new Look(color, size, bold, fill, format, align, lineColor, card);
        }

        /** Bordure blanche épaisse, pour séparer les cartes. */
        Look asCard() {
            return new Look(color, size, bold, fill, format, align, bottomLine, true);
        }
    }

    private record Column(String header, int width, String format, boolean summed) {
    }

    private ReportExcel() {
    }

    static byte[] render(ReportService.Summary summary, List<Map<String, Object>> daily,
                         List<Map<String, Object>> products, List<Map<String, Object>> consumption) {
        ReportExcel excel = new ReportExcel();
        try (XSSFWorkbook book = excel.book; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            List<Map<String, Object>> salesDays = daily.stream()
                    .filter(row -> ReportPdf.number(row.get("revenue")).signum() != 0).toList();
            boolean idle = salesDays.isEmpty() && products.isEmpty() && consumption.isEmpty();
            excel.summary(summary, salesDays, daily.size(), products, idle);
            excel.dailySales(salesDays, daily.size());
            excel.products(products);
            excel.consumption(consumption);
            book.getCreationHelper().createFormulaEvaluator().evaluateAll();
            book.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void summary(ReportService.Summary s, List<Map<String, Object>> salesDays, int periodDays,
                         List<Map<String, Object>> products, boolean idle) {
        Sheet sheet = sheet("Synthèse", 30, 30, 30);
        Look title = Look.text(WHITE).size(20).strong().on(PRIMARY);
        banner(sheet, 0, 36, "Rapport d'activité", title);
        banner(sheet, 1, 22, "Du " + LONG_DATE.format(s.from()) + " au " + LONG_DATE.format(s.to()),
                Look.text(CREAM).size(11).on(PRIMARY).underlined(GOLD));
        logo(sheet, 2, 68);

        cards(sheet, 3, new String[]{"Chiffre d'affaires", "Commandes payées", "Panier moyen"},
                new Number[]{s.revenue(), s.orders(), s.averageBasket()},
                new String[]{MONEY, COUNT, MONEY}, new int[]{PRIMARY, DARK, DARK});
        cards(sheet, 5, new String[]{"Dépenses", "Coût des produits vendus", "Bénéfice estimé"},
                new Number[]{s.expenses(), s.costOfGoods(), s.estimatedProfit()},
                new String[]{MONEY, MONEY, MONEY},
                new int[]{DARK, DARK, s.estimatedProfit().signum() < 0 ? PRIMARY : PROFIT});

        if (idle) {
            banner(sheet, 8, 30, "Aucune activité sur cette période",
                    Look.text(PRIMARY).size(14).strong().aligned(HorizontalAlignment.CENTER));
            banner(sheet, 9, 20, "Aucune vente ni consommation de stock n'a été enregistrée.",
                    Look.text(MUTED).aligned(HorizontalAlignment.CENTER));
        } else if (!salesDays.isEmpty()) {
            highlights(sheet, 8, salesDays, periodDays, products);
        }
    }

    private void cards(Sheet sheet, int rowIndex, String[] names, Number[] values, String[] formats, int[] colors) {
        Row labels = row(sheet, rowIndex, 20);
        Row figures = row(sheet, rowIndex + 1, 30);
        for (int c = 0; c < names.length; c++) {
            put(labels, c, names[c], Look.text(MUTED).on(CREAM).asCard());
            put(figures, c, values[c], Look.text(colors[c]).size(16).strong().on(CREAM).as(formats[c]).asCard());
        }
    }

    private void highlights(Sheet sheet, int rowIndex, List<Map<String, Object>> salesDays, int periodDays,
                            List<Map<String, Object>> products) {
        put(row(sheet, rowIndex, 24), 0, "Points clés", Look.text(PRIMARY).size(13).strong());
        Map<String, Object> best = salesDays.stream()
                .max((x, y) -> ReportPdf.number(x.get("revenue")).compareTo(ReportPdf.number(y.get("revenue"))))
                .orElseThrow();
        BigDecimal average = salesDays.stream().map(row -> ReportPdf.number(row.get("revenue")))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(salesDays.size()), 2, RoundingMode.HALF_UP);
        int next = rowIndex + 1;
        highlight(sheet, next++, "Meilleur jour", LocalDate.parse(String.valueOf(best.get("day"))), DATE);
        highlight(sheet, next++, "Recette du meilleur jour", ReportPdf.number(best.get("revenue")), MONEY);
        highlight(sheet, next++, "Moyenne par jour de vente", average, MONEY);
        highlight(sheet, next++, "Jours avec ventes", salesDays.size() + " sur " + periodDays, TEXT);
        if (!products.isEmpty()) {
            Map<String, Object> top = products.get(0);
            highlight(sheet, next, "Produit le plus vendu", top.get("name") + " ("
                    + ReportPdf.number(top.get("quantity")).stripTrailingZeros().toPlainString() + " vendus)", TEXT);
        }
    }

    private void highlight(Sheet sheet, int rowIndex, String name, Object value, String format) {
        Row row = row(sheet, rowIndex, 18);
        Look look = Look.text(DARK).on(rowIndex % 2 == 0 ? CREAM : null).underlined(LINE);
        put(row, 0, name, look);
        put(row, 1, value, look.as(format));
        put(row, 2, null, look);
        sheet.addMergedRegion(new CellRangeAddress(rowIndex, rowIndex, 1, 2));
    }

    private void dailySales(List<Map<String, Object>> salesDays, int periodDays) {
        Sheet sheet = sheet("Ventes par jour", 26, 24, 45);
        List<Object[]> rows = salesDays.stream().map(row -> new Object[]{
                LocalDate.parse(String.valueOf(row.get("day"))), ReportPdf.number(row.get("revenue")),
                ReportPdf.number(row.get("revenue"))}).toList();
        int end = table(sheet, "Ventes par jour", List.of(new Column("Jour", 26, DATE, false),
                new Column("Chiffre d'affaires", 24, MONEY, true), new Column("", 45, MONEY, false)),
                rows, "Aucun encaissement sur cette période");
        if (!rows.isEmpty()) {
            dataBar(sheet, new CellRangeAddress(HEADER_ROW + 1, HEADER_ROW + rows.size(), 2, 2));
        }
        int hidden = periodDays - rows.size();
        if (!rows.isEmpty() && hidden > 0) {
            put(sheet.createRow(end), 0, hidden + (hidden == 1 ? " jour sans vente non affiché"
                    : " jours sans vente non affichés"), Look.text(MUTED));
        }
    }

    private void products(List<Map<String, Object>> products) {
        Sheet sheet = sheet("Produits", 34, 28, 14, 20);
        table(sheet, "Produits les plus vendus", List.of(new Column("Produit", 34, TEXT, false),
                        new Column("Catégorie", 28, TEXT, false), new Column("Quantité", 14, COUNT, true),
                        new Column("Montant", 20, MONEY, true)),
                products.stream().map(row -> new Object[]{String.valueOf(row.get("name")),
                        String.valueOf(row.get("category")), ReportPdf.number(row.get("quantity")),
                        ReportPdf.number(row.get("amount"))}).toList(),
                "Aucune vente sur cette période");
    }

    private void consumption(List<Map<String, Object>> consumption) {
        Sheet sheet = sheet("Consommation", 40, 14, 18);
        table(sheet, "Consommation des ingrédients", List.of(new Column("Ingrédient", 40, TEXT, false),
                        new Column("Unité", 14, TEXT, false), new Column("Quantité", 18, QUANTITY, false)),
                consumption.stream().map(row -> new Object[]{String.valueOf(row.get("name")),
                        String.valueOf(row.get("unit")), ReportPdf.number(row.get("quantity"))}).toList(),
                "Aucune consommation sur cette période");
    }

    /** Titre, en-têtes figés et filtrables, lignes alternées et total. Renvoie la première ligne libre. */
    private int table(Sheet sheet, String title, List<Column> columns, List<Object[]> rows, String emptyMessage) {
        put(row(sheet, 0, 48), 0, title, Look.text(PRIMARY).size(14).strong());
        logo(sheet, columns.size() - 1, 60);
        Row header = row(sheet, HEADER_ROW, 22);
        for (int c = 0; c < columns.size(); c++) {
            put(header, c, columns.get(c).header(),
                    Look.text(WHITE).strong().on(PRIMARY).aligned(alignment(columns.get(c))));
        }
        sheet.createFreezePane(0, HEADER_ROW + 1);
        sheet.setRepeatingRows(new CellRangeAddress(HEADER_ROW, HEADER_ROW, -1, -1));

        int next = HEADER_ROW + 1;
        if (rows.isEmpty()) {
            banner(sheet, next, 24, emptyMessage, columns.size(),
                    Look.text(MUTED).aligned(HorizontalAlignment.CENTER).underlined(LINE));
            return next + 1;
        }
        for (Object[] values : rows) {
            Row row = row(sheet, next, 18);
            for (int c = 0; c < columns.size(); c++) {
                Column column = columns.get(c);
                put(row, c, values[c], Look.text(DARK).on(next % 2 == 0 ? CREAM : null)
                        .as(format(column, values[c])).aligned(alignment(column)).underlined(LINE));
            }
            next++;
        }
        sheet.setAutoFilter(new CellRangeAddress(HEADER_ROW, next - 1, 0, columns.size() - 1));
        if (columns.stream().noneMatch(Column::summed)) {
            return next;
        }
        Row total = row(sheet, next, 20);
        Look look = Look.text(PRIMARY).strong().underlined(PRIMARY);
        for (int c = 0; c < columns.size(); c++) {
            Column column = columns.get(c);
            Cell cell = put(total, c, c == 0 ? "Total" : null, look.as(column.format()).aligned(alignment(column)));
            if (column.summed()) {
                String letter = CellReference.convertNumToColString(c);
                cell.setCellFormula("SUBTOTAL(9," + letter + (HEADER_ROW + 2) + ":" + letter + next + ")");
            }
        }
        return next + 1;
    }

    /** Le format à décimales laisserait une virgule seule après un nombre entier. */
    private static String format(Column column, Object value) {
        boolean whole = value instanceof BigDecimal number && number.stripTrailingZeros().scale() <= 0;
        return whole && column.format().equals(QUANTITY) ? COUNT : column.format();
    }

    private static HorizontalAlignment alignment(Column column) {
        return column.format().equals(TEXT) || column.format().equals(DATE)
                ? HorizontalAlignment.LEFT : HorizontalAlignment.RIGHT;
    }

    private void dataBar(Sheet sheet, CellRangeAddress range) {
        SheetConditionalFormatting formatting = sheet.getSheetConditionalFormatting();
        ConditionalFormattingRule rule = formatting.createConditionalFormattingRule(color(PRIMARY));
        DataBarFormatting bar = rule.getDataBarFormatting();
        bar.setIconOnly(true); // la barre seule : le montant est déjà dans la colonne voisine
        bar.setWidthMin(0);
        bar.setWidthMax(100);
        bar.getMinThreshold().setRangeType(ConditionalFormattingThreshold.RangeType.NUMBER);
        bar.getMinThreshold().setValue(0d);
        bar.getMaxThreshold().setRangeType(ConditionalFormattingThreshold.RangeType.MAX);
        formatting.addConditionalFormatting(new CellRangeAddress[]{range}, rule);
    }

    /** Logo carré de {@code size} pixels, calé en haut à droite de la colonne donnée. */
    private void logo(Sheet sheet, int column, int size) {
        int picture = book.addPicture(ReportLogo.PNG, Workbook.PICTURE_TYPE_PNG);
        int left = Math.max(0, Math.round(sheet.getColumnWidthInPixels(column)) - size - 6);
        int top = 3;
        ClientAnchor anchor = book.getCreationHelper().createClientAnchor();
        anchor.setAnchorType(ClientAnchor.AnchorType.MOVE_DONT_RESIZE);
        anchor.setCol1(column);
        anchor.setCol2(column);
        anchor.setDx1(left * Units.EMU_PER_PIXEL);
        anchor.setDx2((left + size) * Units.EMU_PER_PIXEL);
        anchor.setDy1(top * Units.EMU_PER_PIXEL);
        // Le bas tombe dans la première ligne qui peut contenir ce qu'il reste de hauteur.
        int row = 0;
        int bottom = top + size;
        while (sheet.getRow(row) != null) {
            int height = Math.round(sheet.getRow(row).getHeightInPoints() * Units.PIXEL_DPI / Units.POINT_DPI);
            if (bottom <= height) {
                break;
            }
            bottom -= height;
            row++;
        }
        anchor.setRow1(0);
        anchor.setRow2(row);
        anchor.setDy2(bottom * Units.EMU_PER_PIXEL);
        sheet.createDrawingPatriarch().createPicture(anchor, picture);
    }

    /** Feuille sans quadrillage, imprimée sur une page de large avec un numéro de page. */
    private Sheet sheet(String name, int... widths) {
        Sheet sheet = book.createSheet(name);
        sheet.setDisplayGridlines(false);
        for (int c = 0; c < widths.length; c++) {
            sheet.setColumnWidth(c, widths[c] * 256);
        }
        sheet.setFitToPage(true);
        sheet.setHorizontallyCenter(true);
        PrintSetup print = sheet.getPrintSetup();
        print.setPaperSize(PrintSetup.A4_PAPERSIZE);
        print.setFitWidth((short) 1);
        print.setFitHeight((short) 0);
        sheet.getFooter().setLeft("Gestion du café");
        sheet.getFooter().setRight("Page &P");
        return sheet;
    }

    private void banner(Sheet sheet, int rowIndex, int height, String text, Look look) {
        banner(sheet, rowIndex, height, text, 3, look);
    }

    /** Texte sur toute la largeur du tableau. */
    private void banner(Sheet sheet, int rowIndex, int height, String text, int columns, Look look) {
        Row row = row(sheet, rowIndex, height);
        for (int c = 0; c < columns; c++) {
            put(row, c, c == 0 ? text : null, look);
        }
        sheet.addMergedRegion(new CellRangeAddress(rowIndex, rowIndex, 0, columns - 1));
    }

    private static Row row(Sheet sheet, int index, int height) {
        Row row = sheet.createRow(index);
        row.setHeightInPoints(height);
        return row;
    }

    private Cell put(Row row, int column, Object value, Look look) {
        Cell cell = row.createCell(column);
        if (value instanceof Number number) {
            cell.setCellValue(number.doubleValue());
        } else if (value instanceof LocalDate date) {
            cell.setCellValue(date);
        } else if (value != null) {
            cell.setCellValue(value.toString());
        }
        cell.setCellStyle(styles.computeIfAbsent(look, this::style));
        return cell;
    }

    private XSSFCellStyle style(Look look) {
        XSSFFont font = book.createFont();
        font.setFontName("Segoe UI");
        font.setFontHeightInPoints((short) look.size());
        font.setBold(look.bold());
        font.setColor(color(look.color()));

        XSSFCellStyle style = book.createCellStyle();
        style.setFont(font);
        style.setAlignment(look.align());
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        style.setIndention((short) 1);
        style.setDataFormat(book.createDataFormat().getFormat(look.format()));
        if (look.fill() != null) {
            style.setFillForegroundColor(color(look.fill()));
            style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        }
        if (look.card()) {
            style.setBorderLeft(BorderStyle.THICK);
            style.setBorderRight(BorderStyle.THICK);
            style.setLeftBorderColor(color(WHITE));
            style.setRightBorderColor(color(WHITE));
        }
        if (look.bottomLine() != null) {
            style.setBorderBottom(look.bottomLine() == GOLD ? BorderStyle.THICK : BorderStyle.THIN);
            style.setBottomBorderColor(color(look.bottomLine()));
        }
        return style;
    }

    private static XSSFColor color(int rgb) {
        return new XSSFColor(new byte[]{(byte) (rgb >> 16), (byte) (rgb >> 8), (byte) rgb}, null);
    }
}
