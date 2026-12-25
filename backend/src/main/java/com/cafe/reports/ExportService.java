package com.cafe.reports;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;

@Service
@RequiredArgsConstructor
public class ExportService {
    private final ReportService reports;

    public byte[] excel(LocalDate from, LocalDate to) {
        return ReportExcel.render(reports.summary(from, to), reports.daily(from, to),
                reports.topProducts(from, to, 100), reports.consumption(from, to));
    }

    public byte[] pdf(LocalDate from, LocalDate to) {
        return ReportPdf.render(reports.summary(from, to), reports.daily(from, to),
                reports.topProducts(from, to, 100), reports.consumption(from, to));
    }
}
