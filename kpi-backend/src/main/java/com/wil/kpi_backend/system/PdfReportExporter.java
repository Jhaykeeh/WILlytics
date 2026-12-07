package com.wil.kpi_backend.system;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.ColumnText;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfPageEventHelper;
import com.lowagie.text.pdf.PdfWriter;
import com.wil.kpi_backend.system.dto.SystemDtos;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * Renders the KPI summary report as a landscape A4 PDF. Pure function of its input: no database
 * access, no audit logging (SystemService does both).
 */
final class PdfReportExporter {

    static final ZoneId REPORT_ZONE = ZoneId.of("Asia/Manila");

    private static final int MAX_EVIDENCE_PER_KPI = 5;
    private static final Color BRAND = new Color(0x0B, 0x3D, 0x2E);
    private static final Color BORDER = new Color(0xD5, 0xDB, 0xD8);
    private static final Color ZEBRA = new Color(0xF4, 0xF7, 0xF5);
    private static final Color MUTED = new Color(0x5B, 0x66, 0x61);
    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH);

    private static final String[] HEADERS = {
            "KPI", "Cycle", "Category", "Type", "Target", "Weight", "Actual", "Expected",
            "Status", "Owners", "Verified evidence", "Root causes"
    };
    private static final float[] WIDTHS = {15f, 8f, 9f, 7f, 6f, 5.5f, 6f, 6.5f, 7f, 11f, 12f, 11f};

    private PdfReportExporter() {
    }

    static byte[] render(SystemDtos.ReportPdfDto report) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4.rotate(), 28, 28, 32, 40);
        try {
            PdfWriter writer = PdfWriter.getInstance(document, out);
            writer.setPageEvent(new FooterEvent());
            document.addTitle("WILlytics KPI Report");
            document.addCreator("WILlytics");
            document.open();

            addHeader(document, report);
            if (report.rows().isEmpty()) {
                document.add(new Paragraph("No KPIs match the selected filters.", font(10, Font.NORMAL, MUTED)));
            } else {
                document.add(buildTable(report.rows()));
            }
            document.close();
        } catch (DocumentException ex) {
            throw new IllegalStateException("Unable to generate the PDF report", ex);
        }
        return out.toByteArray();
    }

    private static void addHeader(Document document, SystemDtos.ReportPdfDto report) throws DocumentException {
        document.add(new Paragraph("WILlytics KPI Report", font(18, Font.BOLD, BRAND)));

        Paragraph meta = new Paragraph();
        meta.setSpacingBefore(4);
        meta.setLeading(12);
        meta.add(new Phrase("Generated: ", font(9, Font.BOLD, Color.BLACK)));
        meta.add(new Phrase(DATE_TIME.format(report.generatedAt().atZone(REPORT_ZONE)) + " (Asia/Manila)\n",
                font(9, Font.NORMAL, Color.BLACK)));
        meta.add(new Phrase("Cycle: ", font(9, Font.BOLD, Color.BLACK)));
        meta.add(new Phrase(clean(report.cycleLabel()) + "     ", font(9, Font.NORMAL, Color.BLACK)));
        meta.add(new Phrase("Category: ", font(9, Font.BOLD, Color.BLACK)));
        meta.add(new Phrase(clean(report.categoryLabel()) + "     ", font(9, Font.NORMAL, Color.BLACK)));
        meta.add(new Phrase("Status: ", font(9, Font.BOLD, Color.BLACK)));
        meta.add(new Phrase(clean(report.statusLabel()), font(9, Font.NORMAL, Color.BLACK)));
        document.add(meta);

        Paragraph summary = new Paragraph(summaryLine(report.rows()), font(9, Font.NORMAL, MUTED));
        summary.setSpacingBefore(6);
        summary.setSpacingAfter(8);
        document.add(summary);
    }

    private static String summaryLine(List<SystemDtos.ReportPdfRowDto> rows) {
        return "KPIs in report: " + rows.size()
                + "   |   On track: " + count(rows, "ON_TRACK")
                + "   At risk: " + count(rows, "AT_RISK")
                + "   Off track: " + count(rows, "OFF_TRACK")
                + "   No data: " + count(rows, "NO_DATA");
    }

    private static long count(List<SystemDtos.ReportPdfRowDto> rows, String status) {
        return rows.stream().filter(row -> status.equals(row.status())).count();
    }

    private static PdfPTable buildTable(List<SystemDtos.ReportPdfRowDto> rows) throws DocumentException {
        PdfPTable table = new PdfPTable(HEADERS.length);
        table.setWidthPercentage(100);
        table.setWidths(WIDTHS);
        table.setHeaderRows(1);

        Font headerFont = font(7.5f, Font.BOLD, Color.WHITE);
        for (String header : HEADERS) {
            PdfPCell cell = new PdfPCell(new Phrase(header, headerFont));
            cell.setBackgroundColor(BRAND);
            cell.setBorderColor(BRAND);
            cell.setPadding(4);
            table.addCell(cell);
        }

        Font body = font(7, Font.NORMAL, Color.BLACK);
        for (int i = 0; i < rows.size(); i++) {
            SystemDtos.ReportPdfRowDto row = rows.get(i);
            Color background = i % 2 == 1 ? ZEBRA : Color.WHITE;
            table.addCell(cell(row.kpiName(), font(7, Font.BOLD, Color.BLACK), background));
            table.addCell(cell(row.cycleName(), body, background));
            table.addCell(cell(row.categoryName(), body, background));
            table.addCell(cell(row.type(), body, background));
            table.addCell(cell(row.target(), body, background));
            table.addCell(cell(withSuffix(row.weight(), "%"), body, background));
            table.addCell(cell(withSuffix(row.actualRate(), "%"), body, background));
            table.addCell(cell(withSuffix(row.expectedRate(), "%"), body, background));
            table.addCell(cell(row.status() == null ? "" : row.status().replace('_', ' '),
                    font(7, Font.BOLD, statusColor(row.status())), background));
            table.addCell(cell(row.owners(), body, background));
            table.addCell(cell(evidenceText(row.evidenceRefs()), body, background));
            table.addCell(cell(row.rootCauseSummary(), body, background));
        }
        return table;
    }

    private static String evidenceText(List<String> refs) {
        if (refs == null || refs.isEmpty()) {
            return "";
        }
        List<String> shown = refs.subList(0, Math.min(refs.size(), MAX_EVIDENCE_PER_KPI));
        String text = String.join("\n", shown);
        int hidden = refs.size() - shown.size();
        return hidden > 0 ? text + "\n+" + hidden + " more" : text;
    }

    private static String withSuffix(String value, String suffix) {
        return value == null || value.isBlank() ? "" : value + suffix;
    }

    private static Color statusColor(String status) {
        if (status == null) {
            return Color.BLACK;
        }
        return switch (status) {
            case "ON_TRACK" -> new Color(0x1B, 0x7F, 0x4B);
            case "AT_RISK" -> new Color(0xB4, 0x6A, 0x00);
            case "OFF_TRACK" -> new Color(0xB4, 0x23, 0x18);
            default -> MUTED;
        };
    }

    private static PdfPCell cell(String text, Font font, Color background) {
        String value = clean(text);
        PdfPCell cell = new PdfPCell(new Phrase(value.isEmpty() ? "-" : value, font));
        cell.setBackgroundColor(background);
        cell.setBorderColor(BORDER);
        cell.setPadding(4);
        return cell;
    }

    private static Font font(float size, int style, Color color) {
        return FontFactory.getFont(FontFactory.HELVETICA, size, style, color);
    }

    // Strips control characters (keeps line breaks) so odd input can't break the layout.
    private static String clean(String value) {
        return value == null ? "" : value.replaceAll("[\\p{Cntrl}&&[^\\n]]", "").trim();
    }

    private static final class FooterEvent extends PdfPageEventHelper {
        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            Phrase footer = new Phrase("WILlytics KPI Report  -  Page " + writer.getPageNumber(),
                    font(8, Font.NORMAL, MUTED));
            ColumnText.showTextAligned(writer.getDirectContent(), Element.ALIGN_CENTER, footer,
                    (document.right() + document.left()) / 2, document.bottom() - 18, 0);
        }
    }
}