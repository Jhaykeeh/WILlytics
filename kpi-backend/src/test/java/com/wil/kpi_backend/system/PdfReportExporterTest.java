package com.wil.kpi_backend.system;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import com.wil.kpi_backend.system.dto.SystemDtos;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PdfReportExporterTest {

    private static SystemDtos.ReportPdfRowDto row(String name, String owners, List<String> evidence) {
        return new SystemDtos.ReportPdfRowDto(name, "AY 2026-2027 1st Sem", "Workshops", "COUNT",
                "12", "25", "33.3", "50", "AT_RISK", owners, evidence, "Resource constraints (2)");
    }

    private static SystemDtos.ReportPdfDto report(List<SystemDtos.ReportPdfRowDto> rows) {
        return new SystemDtos.ReportPdfDto(Instant.parse("2026-12-07T02:00:00Z"),
                "All cycles", "Workshops", "AT RISK", rows);
    }

    private static String text(byte[] pdf, int page) throws IOException {
        PdfReader reader = new PdfReader(pdf);
        try {
            return new PdfTextExtractor(reader).getTextFromPage(page);
        } finally {
            reader.close();
        }
    }

    private static int pages(byte[] pdf) throws IOException {
        PdfReader reader = new PdfReader(pdf);
        try {
            return reader.getNumberOfPages();
        } finally {
            reader.close();
        }
    }

    @Test
    void producesAValidPdfWithTitleFiltersAndRowData() throws IOException {
        byte[] pdf = PdfReportExporter.render(report(List.of(
                row("Run 12 workshops", "Jane Cruz, Juan Dela Cruz", List.of("LINK: https://example.org/a")))));

        assertEquals("%PDF", new String(pdf, 0, 4, StandardCharsets.US_ASCII));
        String text = text(pdf, 1);
        assertTrue(text.contains("WILlytics KPI Report"));
        assertTrue(text.contains("Run 12 workshops"));
        assertTrue(text.contains("Jane Cruz"));
        assertTrue(text.contains("All cycles"));
        assertTrue(text.contains("AT RISK"));
        assertTrue(text.contains("Resource constraints"));
    }

    @Test
    void emptyReportStillRendersAMessageInsteadOfFailing() throws IOException {
        byte[] pdf = PdfReportExporter.render(report(List.of()));
        assertTrue(text(pdf, 1).contains("No KPIs match the selected filters."));
    }

    @Test
    void manyRowsWithVeryLongNamesSpanMultiplePages() throws IOException {
        String longName = "Number of student-led startups incubated and mentored through the full WIL program ".repeat(4);
        String longOwners = "Maria Fernanda Gonzales-Villanueva, Juan Carlos Dela Cruz-Santos, ".repeat(3);
        List<SystemDtos.ReportPdfRowDto> rows = new ArrayList<>();
        for (int i = 0; i < 120; i++) {
            rows.add(row(longName + i, longOwners, List.of("FILE: report-" + i + ".pdf")));
        }
        byte[] pdf = PdfReportExporter.render(report(rows));

        assertTrue(pages(pdf) > 1);
        assertTrue(text(pdf, 2).contains("Page 2"));
    }

    @Test
    void evidenceBeyondTheCapIsSummarised() throws IOException {
        List<String> evidence = new ArrayList<>();
        for (int i = 1; i <= 8; i++) {
            evidence.add("LINK: https://example.org/" + i);
        }
        byte[] pdf = PdfReportExporter.render(report(List.of(row("KPI A", "Jane Cruz", evidence))));
        assertTrue(text(pdf, 1).contains("+3 more"));
    }
}