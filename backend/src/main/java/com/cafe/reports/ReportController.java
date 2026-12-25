package com.cafe.reports;

import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/reports")
@PreAuthorize("hasAuthority('REPORT_VIEW')")
@RequiredArgsConstructor
public class ReportController {
    private final ReportService reports;
    private final ExportService exports;

    @GetMapping("/dashboard")
    ReportService.Dashboard dashboard() {
        return reports.dashboard();
    }

    @GetMapping("/summary")
    ReportService.Summary summary(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return reports.summary(from, to);
    }

    @GetMapping("/daily")
    List<Map<String, Object>> daily(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                    @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return reports.daily(from, to);
    }

    @GetMapping("/export.{format:xlsx|pdf}")
    ResponseEntity<byte[]> export(@PathVariable String format,
                                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        boolean pdf = format.equals("pdf");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, pdf ? "application/pdf"
                        : "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("rapport-" + from + "-" + to + "." + format).build().toString())
                .body(pdf ? exports.pdf(from, to) : exports.excel(from, to));
    }
}
