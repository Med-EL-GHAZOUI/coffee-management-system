package com.cafe.reports;

import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ExportService {
    private final ReportService reports;

    private record Section(String title, List<String> headers, List<List<Object>> rows) {
    }

    private List<Section> sections(LocalDate from, LocalDate to) {
        ReportService.Summary s = reports.summary(from, to);
        List<Section> sections = new ArrayList<>();
        sections.add(new Section("Synthèse", List.of("Indicateur", "Valeur"), List.of(
                List.of("Chiffre d'affaires (MAD)", s.revenue()),
                List.of("Commandes payées", s.orders()),
                List.of("Panier moyen", s.averageBasket()),
                List.of("Dépenses", s.expenses()),
                List.of("Coût d'achat des produits vendus", s.costOfGoods()),
                List.of("Bénéfice estimé", s.estimatedProfit()))));
        sections.add(table("Ventes par jour", reports.daily(from, to), List.of("Jour", "CA"), "day", "revenue"));
        sections.add(table("Produits", reports.topProducts(from, to, 100),
                List.of("Produit", "Catégorie", "Quantité", "Montant"), "name", "category", "quantity", "amount"));
        sections.add(table("Consommation", reports.consumption(from, to),
                List.of("Ingrédient", "Unité", "Quantité"), "name", "unit", "quantity"));
        return sections;
    }

    private static Section table(String title, List<Map<String, Object>> data, List<String> headers, String... keys) {
        return new Section(title, headers,
                data.stream().map(row -> java.util.Arrays.stream(keys).map(row::get).toList()).toList());
    }

    public byte[] excel(LocalDate from, LocalDate to) {
        try (Workbook book = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle bold = book.createCellStyle();
            org.apache.poi.ss.usermodel.Font font = book.createFont();
            font.setBold(true);
            bold.setFont(font);
            for (Section section : sections(from, to)) {
                Sheet sheet = book.createSheet(section.title());
                Row header = sheet.createRow(0);
                for (int c = 0; c < section.headers().size(); c++) {
                    Cell cell = header.createCell(c);
                    cell.setCellValue(section.headers().get(c));
                    cell.setCellStyle(bold);
                    sheet.setColumnWidth(c, 30 * 256);
                }
                for (int r = 0; r < section.rows().size(); r++) {
                    Row row = sheet.createRow(r + 1);
                    List<Object> values = section.rows().get(r);
                    for (int c = 0; c < values.size(); c++) {
                        Object value = values.get(c);
                        if (value instanceof Number number) {
                            row.createCell(c).setCellValue(number.doubleValue());
                        } else {
                            row.createCell(c).setCellValue(String.valueOf(value));
                        }
                    }
                }
            }
            book.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public byte[] pdf(LocalDate from, LocalDate to) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4);
        PdfWriter.getInstance(document, out);
        document.open();
        document.add(new Paragraph("Rapport du " + from + " au " + to,
                FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16)));
        for (Section section : sections(from, to)) {
            Paragraph title = new Paragraph(section.title(), FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12));
            title.setSpacingBefore(14);
            title.setSpacingAfter(6);
            document.add(title);
            PdfPTable table = new PdfPTable(section.headers().size());
            table.setWidthPercentage(100);
            section.headers().forEach(h -> table.addCell(new Phrase(h, FontFactory.getFont(FontFactory.HELVETICA_BOLD))));
            section.rows().forEach(row -> row.forEach(v -> table.addCell(String.valueOf(v))));
            document.add(table);
        }
        document.close();
        return out.toByteArray();
    }
}
