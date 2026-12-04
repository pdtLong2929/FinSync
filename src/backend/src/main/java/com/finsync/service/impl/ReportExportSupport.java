package com.finsync.service.impl;

import com.finsync.dto.ReportDtos.CategoryBreakdownItem;
import com.finsync.dto.ReportDtos.CurrencyCashflowReport;
import com.finsync.dto.ReportDtos.DailyCashflowPoint;
import com.finsync.dto.ReportDtos.ExportedReportFile;
import com.finsync.dto.ReportDtos.GroupExpenseSummaryReportResponse;
import com.finsync.dto.ReportDtos.GroupMemberReportItem;
import com.finsync.dto.ReportDtos.PersonalCashflowReportResponse;
import com.finsync.dto.ReportExportFormat;
import com.finsync.exception.ApiException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Zero-dependency OOXML (.xlsx) and PDF 1.4 exporter for personal and group financial reports.
 */
public final class ReportExportSupport {

    public static final String PDF_CONTENT_TYPE = "application/pdf";
    public static final String EXCEL_CONTENT_TYPE =
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private ReportExportSupport() {}

    public record CellValue(String raw, boolean numeric) {
        public static CellValue text(String value) {
            return new CellValue(value == null ? "" : value, false);
        }

        public static CellValue number(String numericValue) {
            return new CellValue(numericValue == null || numericValue.isBlank() ? "0" : numericValue, true);
        }
    }

    public record SheetData(String name, List<String> headers, List<List<CellValue>> rows) {}

    private record PdfLine(String text, boolean bold, int fontSize) {}

    public static ExportedReportFile exportPersonalCashflow(
            PersonalCashflowReportResponse report,
            ReportExportFormat format
    ) {
        if (format == null) {
            throw ApiException.invalid("format", "format must be PDF or EXCEL");
        }
        String baseName = "finsync-personal-cashflow-" + report.fromDate() + "-to-" + report.toDate();
        if (format == ReportExportFormat.EXCEL) {
            byte[] bytes = buildXlsx(buildPersonalSheets(report));
            return new ExportedReportFile(baseName + ".xlsx", EXCEL_CONTENT_TYPE, bytes);
        }
        byte[] bytes = buildPdf(buildPersonalPdfLines(report));
        return new ExportedReportFile(baseName + ".pdf", PDF_CONTENT_TYPE, bytes);
    }

    public static ExportedReportFile exportGroupSummary(
            GroupExpenseSummaryReportResponse report,
            ReportExportFormat format
    ) {
        if (format == null) {
            throw ApiException.invalid("format", "format must be PDF or EXCEL");
        }
        String slug = sanitizeSlug(report.groupName());
        String baseName = "finsync-group-" + slug + "-summary";
        if (format == ReportExportFormat.EXCEL) {
            byte[] bytes = buildXlsx(buildGroupSheets(report));
            return new ExportedReportFile(baseName + ".xlsx", EXCEL_CONTENT_TYPE, bytes);
        }
        byte[] bytes = buildPdf(buildGroupPdfLines(report));
        return new ExportedReportFile(baseName + ".pdf", PDF_CONTENT_TYPE, bytes);
    }

    private static List<SheetData> buildPersonalSheets(PersonalCashflowReportResponse report) {
        List<List<CellValue>> summaryRows = new ArrayList<>();
        List<List<CellValue>> categoryRows = new ArrayList<>();
        List<List<CellValue>> dailyRows = new ArrayList<>();

        for (CurrencyCashflowReport c : report.currencies()) {
            summaryRows.add(List.of(
                    CellValue.text(report.fromDate().toString()),
                    CellValue.text(report.toDate().toString()),
                    CellValue.text(c.currencyCode().name()),
                    CellValue.number(c.totalIncome()),
                    CellValue.number(c.totalExpense()),
                    CellValue.number(c.netCashflow()),
                    CellValue.number(Long.toString(c.transactionCount()))
            ));
            for (CategoryBreakdownItem item : c.expenseByCategory()) {
                categoryRows.add(List.of(
                        CellValue.text(c.currencyCode().name()),
                        CellValue.text("EXPENSE"),
                        CellValue.text(item.categoryName()),
                        CellValue.number(item.amount()),
                        CellValue.number(item.sharePercent()),
                        CellValue.number(Long.toString(item.transactionCount()))
                ));
            }
            for (CategoryBreakdownItem item : c.incomeByCategory()) {
                categoryRows.add(List.of(
                        CellValue.text(c.currencyCode().name()),
                        CellValue.text("INCOME"),
                        CellValue.text(item.categoryName()),
                        CellValue.number(item.amount()),
                        CellValue.number(item.sharePercent()),
                        CellValue.number(Long.toString(item.transactionCount()))
                ));
            }
            for (DailyCashflowPoint point : c.dailySeries()) {
                dailyRows.add(List.of(
                        CellValue.text(c.currencyCode().name()),
                        CellValue.text(point.date().toString()),
                        CellValue.number(point.income()),
                        CellValue.number(point.expense()),
                        CellValue.number(point.net())
                ));
            }
        }

        return List.of(
                new SheetData(
                        "Summary",
                        List.of("From Date", "To Date", "Currency", "Total Income", "Total Expense", "Net Cashflow", "Transactions"),
                        summaryRows
                ),
                new SheetData(
                        "Categories",
                        List.of("Currency", "Type", "Category", "Amount", "Share %", "Transactions"),
                        categoryRows
                ),
                new SheetData(
                        "Daily Cashflow",
                        List.of("Currency", "Date", "Income", "Expense", "Net"),
                        dailyRows
                )
        );
    }

    private static List<SheetData> buildGroupSheets(GroupExpenseSummaryReportResponse report) {
        String fromText = report.fromDate() == null ? "ALL" : report.fromDate().toString();
        String toText = report.toDate() == null ? "ALL" : report.toDate().toString();
        List<List<CellValue>> summaryRows = List.of(List.of(
                CellValue.text(report.groupName()),
                CellValue.text(report.currencyCode().name()),
                CellValue.text(fromText),
                CellValue.text(toText),
                CellValue.number(report.totalExpenses()),
                CellValue.number(report.membersFundedTotal()),
                CellValue.number(report.groupFundTotal()),
                CellValue.number(Long.toString(report.expenseCount())),
                CellValue.number(report.totalFundContributions()),
                CellValue.number(report.totalFundRefunds()),
                CellValue.number(report.currentFundBalance()),
                CellValue.number(report.totalSettlementsRecorded()),
                CellValue.number(Long.toString(report.settlementCount()))
        ));

        List<List<CellValue>> categoryRows = report.byCategory().stream()
                .map(item -> List.of(
                        CellValue.text(item.categoryName()),
                        CellValue.number(item.amount()),
                        CellValue.number(item.sharePercent()),
                        CellValue.number(Long.toString(item.transactionCount()))
                ))
                .toList();

        List<List<CellValue>> memberRows = report.byMember().stream()
                .map(m -> List.of(
                        CellValue.text(m.displayName()),
                        CellValue.text(m.status().name()),
                        CellValue.text(m.guest() ? "GUEST" : "REGISTERED"),
                        CellValue.number(m.paidOutOfPocket()),
                        CellValue.number(m.totalShare()),
                        CellValue.number(m.fundContributed()),
                        CellValue.number(m.fundRefunded()),
                        CellValue.number(m.settlementsPaid()),
                        CellValue.number(m.settlementsReceived()),
                        CellValue.number(m.currentNetBalance())
                ))
                .toList();

        return List.of(
                new SheetData(
                        "Summary",
                        List.of("Group", "Currency", "From Date", "To Date", "Total Expenses",
                                "Members Funded", "Group Fund Spent", "Expense Count",
                                "Fund Contributed", "Fund Refunded", "Current Fund Balance",
                                "Settlements Recorded", "Settlement Count"),
                        summaryRows
                ),
                new SheetData(
                        "Categories",
                        List.of("Category", "Amount", "Share %", "Expenses"),
                        categoryRows
                ),
                new SheetData(
                        "Members",
                        List.of("Member", "Status", "Account Type", "Paid Out Of Pocket",
                                "Total Share", "Fund Contributed", "Fund Refunded",
                                "Settlements Paid", "Settlements Received", "Current Net Balance"),
                        memberRows
                )
        );
    }

    private static List<PdfLine> buildPersonalPdfLines(PersonalCashflowReportResponse report) {
        List<PdfLine> lines = new ArrayList<>();
        lines.add(new PdfLine("FinSync - Personal Financial Cashflow Report", true, 14));
        lines.add(new PdfLine("Period: " + report.fromDate() + " to " + report.toDate() + " (PERSONAL scope only)", false, 10));
        lines.add(new PdfLine("", false, 10));

        for (CurrencyCashflowReport c : report.currencies()) {
            lines.add(new PdfLine("Currency: " + c.currencyCode().name(), true, 12));
            lines.add(new PdfLine("  Total Income:  " + c.totalIncome() + " " + c.currencyCode(), false, 10));
            lines.add(new PdfLine("  Total Expense: " + c.totalExpense() + " " + c.currencyCode(), false, 10));
            lines.add(new PdfLine("  Net Cashflow:  " + c.netCashflow() + " " + c.currencyCode()
                    + " (" + c.transactionCount() + " transactions)", false, 10));
            lines.add(new PdfLine("  Expense Categories:", true, 10));
            if (c.expenseByCategory().isEmpty()) {
                lines.add(new PdfLine("    - None", false, 9));
            } else {
                for (CategoryBreakdownItem item : c.expenseByCategory()) {
                    lines.add(new PdfLine("    - " + item.categoryName() + ": " + item.amount()
                            + " " + c.currencyCode() + " (" + item.sharePercent() + "%, "
                            + item.transactionCount() + " tx)", false, 9));
                }
            }
            lines.add(new PdfLine("  Income Categories:", true, 10));
            if (c.incomeByCategory().isEmpty()) {
                lines.add(new PdfLine("    - None", false, 9));
            } else {
                for (CategoryBreakdownItem item : c.incomeByCategory()) {
                    lines.add(new PdfLine("    - " + item.categoryName() + ": " + item.amount()
                            + " " + c.currencyCode() + " (" + item.sharePercent() + "%, "
                            + item.transactionCount() + " tx)", false, 9));
                }
            }
            lines.add(new PdfLine("", false, 10));
        }
        return lines;
    }

    private static List<PdfLine> buildGroupPdfLines(GroupExpenseSummaryReportResponse report) {
        List<PdfLine> lines = new ArrayList<>();
        lines.add(new PdfLine("FinSync - Group Expense Summary Report", true, 14));
        String periodText = (report.fromDate() == null && report.toDate() == null)
                ? "All Time"
                : (report.fromDate() == null ? "..." : report.fromDate().toString())
                  + " to " + (report.toDate() == null ? "..." : report.toDate().toString());
        lines.add(new PdfLine("Group: " + report.groupName() + " | Currency: " + report.currencyCode()
                + " | Period: " + periodText, false, 10));
        lines.add(new PdfLine("", false, 10));

        lines.add(new PdfLine("Overview", true, 12));
        lines.add(new PdfLine("  Total Expenses (" + report.expenseCount() + "): "
                + report.totalExpenses() + " " + report.currencyCode(), false, 10));
        lines.add(new PdfLine("  Members Funded: " + report.membersFundedTotal()
                + " | Group Fund Spent: " + report.groupFundTotal(), false, 10));
        lines.add(new PdfLine("  Fund Contributions: " + report.totalFundContributions()
                + " | Refunds: " + report.totalFundRefunds()
                + " | Current Fund Balance: " + report.currentFundBalance(), false, 10));
        lines.add(new PdfLine("  Settlements Recorded (" + report.settlementCount() + "): "
                + report.totalSettlementsRecorded() + " " + report.currencyCode(), false, 10));
        lines.add(new PdfLine("", false, 10));

        lines.add(new PdfLine("Expenses by Category", true, 12));
        if (report.byCategory().isEmpty()) {
            lines.add(new PdfLine("  - None", false, 9));
        } else {
            for (CategoryBreakdownItem item : report.byCategory()) {
                lines.add(new PdfLine("  - " + item.categoryName() + ": " + item.amount()
                        + " " + report.currencyCode() + " (" + item.sharePercent() + "%, "
                        + item.transactionCount() + " expenses)", false, 9));
            }
        }
        lines.add(new PdfLine("", false, 10));

        lines.add(new PdfLine("Member Breakdown", true, 12));
        for (GroupMemberReportItem m : report.byMember()) {
            lines.add(new PdfLine("  - " + m.displayName() + " [" + m.status() + (m.guest() ? ", GUEST" : "") + "]: "
                    + "Paid=" + m.paidOutOfPocket()
                    + ", Share=" + m.totalShare()
                    + ", FundIn=" + m.fundContributed()
                    + ", Net=" + m.currentNetBalance(), false, 9));
        }
        return lines;
    }

    public static byte[] buildXlsx(List<SheetData> sheets) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream();
             ZipOutputStream zip = new ZipOutputStream(out, StandardCharsets.UTF_8)) {

            writeZipEntry(zip, "[Content_Types].xml", buildContentTypesXml(sheets.size()));
            writeZipEntry(zip, "_rels/.rels", """
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                      <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
                    </Relationships>
                    """);
            writeZipEntry(zip, "xl/workbook.xml", buildWorkbookXml(sheets));
            writeZipEntry(zip, "xl/_rels/workbook.xml.rels", buildWorkbookRelsXml(sheets.size()));
            writeZipEntry(zip, "xl/styles.xml", buildStylesXml());

            for (int i = 0; i < sheets.size(); i++) {
                writeZipEntry(zip, "xl/worksheets/sheet" + (i + 1) + ".xml", buildSheetXml(sheets.get(i)));
            }
            zip.finish();
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to generate XLSX export", ex);
        }
    }

    private static void writeZipEntry(ZipOutputStream zip, String name, String xml) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(xml.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }

    private static String buildContentTypesXml(int sheetCount) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n");
        sb.append("<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">\n");
        sb.append("  <Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>\n");
        sb.append("  <Default Extension=\"xml\" ContentType=\"application/xml\"/>\n");
        sb.append("  <Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>\n");
        sb.append("  <Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>\n");
        for (int i = 1; i <= sheetCount; i++) {
            sb.append("  <Override PartName=\"/xl/worksheets/sheet").append(i)
                    .append(".xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>\n");
        }
        sb.append("</Types>");
        return sb.toString();
    }

    private static String buildWorkbookXml(List<SheetData> sheets) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n");
        sb.append("<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" ")
                .append("xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">\n");
        sb.append("  <sheets>\n");
        for (int i = 0; i < sheets.size(); i++) {
            String safeName = sanitizeSheetName(sheets.get(i).name(), i + 1);
            sb.append("    <sheet name=\"").append(escapeXml(safeName))
                    .append("\" sheetId=\"").append(i + 1)
                    .append("\" r:id=\"rId").append(i + 1).append("\"/>\n");
        }
        sb.append("  </sheets>\n</workbook>");
        return sb.toString();
    }

    private static String buildWorkbookRelsXml(int sheetCount) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n");
        sb.append("<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">\n");
        for (int i = 1; i <= sheetCount; i++) {
            sb.append("  <Relationship Id=\"rId").append(i)
                    .append("\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet")
                    .append(i).append(".xml\"/>\n");
        }
        sb.append("  <Relationship Id=\"rId").append(sheetCount + 1)
                .append("\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>\n");
        sb.append("</Relationships>");
        return sb.toString();
    }

    private static String buildStylesXml() {
        return """
                <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                  <fonts count="2">
                    <font><sz val="11"/><name val="Calibri"/></font>
                    <font><b/><sz val="11"/><name val="Calibri"/></font>
                  </fonts>
                  <fills count="2">
                    <fill><patternFill patternType="none"/></fill>
                    <fill><patternFill patternType="gray125"/></fill>
                  </fills>
                  <borders count="1">
                    <border><left/><right/><top/><bottom/><diagonal/></border>
                  </borders>
                  <cellStyleXfs count="1">
                    <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
                  </cellStyleXfs>
                  <cellXfs count="2">
                    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
                    <xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/>
                  </cellXfs>
                </styleSheet>
                """;
    }

    private static String buildSheetXml(SheetData sheet) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n");
        sb.append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">\n");
        sb.append("  <sheetData>\n");

        int rowIndex = 1;
        if (!sheet.headers().isEmpty()) {
            sb.append("    <row r=\"").append(rowIndex).append("\">\n");
            for (int c = 0; c < sheet.headers().size(); c++) {
                String ref = toColRef(c) + rowIndex;
                sb.append("      <c r=\"").append(ref).append("\" s=\"1\" t=\"inlineStr\"><is><t>")
                        .append(escapeXml(sheet.headers().get(c))).append("</t></is></c>\n");
            }
            sb.append("    </row>\n");
            rowIndex++;
        }

        for (List<CellValue> row : sheet.rows()) {
            sb.append("    <row r=\"").append(rowIndex).append("\">\n");
            for (int c = 0; c < row.size(); c++) {
                String ref = toColRef(c) + rowIndex;
                CellValue cell = row.get(c);
                if (cell.numeric()) {
                    sb.append("      <c r=\"").append(ref).append("\" t=\"n\"><v>")
                            .append(escapeXml(cell.raw())).append("</v></c>\n");
                } else {
                    sb.append("      <c r=\"").append(ref).append("\" t=\"inlineStr\"><is><t>")
                            .append(escapeXml(cell.raw())).append("</t></is></c>\n");
                }
            }
            sb.append("    </row>\n");
            rowIndex++;
        }

        sb.append("  </sheetData>\n</worksheet>");
        return sb.toString();
    }

    public static byte[] buildPdf(List<PdfLine> lines) {
        List<PdfLine> wrapped = wrapPdfLines(lines, 96);
        int linesPerPage = 46;
        List<List<PdfLine>> pages = new ArrayList<>();
        for (int i = 0; i < wrapped.size(); i += linesPerPage) {
            pages.add(wrapped.subList(i, Math.min(wrapped.size(), i + linesPerPage)));
        }
        if (pages.isEmpty()) {
            pages.add(List.of(new PdfLine("Empty report", false, 10)));
        }

        int totalObjects = 4 + (pages.size() * 2);
        List<String> objects = new ArrayList<>(totalObjects);

        StringBuilder kids = new StringBuilder();
        for (int p = 0; p < pages.size(); p++) {
            if (p > 0) {
                kids.append(' ');
            }
            kids.append(5 + (p * 2)).append(" 0 R");
        }

        objects.add("1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n");
        objects.add("2 0 obj\n<< /Type /Pages /Kids [" + kids + "] /Count " + pages.size() + " >>\nendobj\n");
        objects.add("3 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n");
        objects.add("4 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold >>\nendobj\n");

        for (int p = 0; p < pages.size(); p++) {
            int pageObjId = 5 + (p * 2);
            int contentObjId = pageObjId + 1;
            String stream = buildPdfPageStream(pages.get(p));
            byte[] streamBytes = stream.getBytes(StandardCharsets.US_ASCII);

            objects.add(pageObjId + " 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] "
                    + "/Resources << /Font << /F1 3 0 R /F2 4 0 R >> >> /Contents " + contentObjId
                    + " 0 R >>\nendobj\n");
            objects.add(contentObjId + " 0 obj\n<< /Length " + streamBytes.length + " >>\nstream\n"
                    + stream + "endstream\nendobj\n");
        }

        ByteArrayOutputStream pdf = new ByteArrayOutputStream();
        writeAscii(pdf, "%PDF-1.4\n");

        List<Integer> offsets = new ArrayList<>(totalObjects + 1);
        offsets.add(0);
        for (String obj : objects) {
            offsets.add(pdf.size());
            writeAscii(pdf, obj);
        }

        int xrefOffset = pdf.size();
        writeAscii(pdf, "xref\n");
        writeAscii(pdf, "0 " + (totalObjects + 1) + "\n");
        writeAscii(pdf, "0000000000 65535 f \n");
        for (int i = 1; i <= totalObjects; i++) {
            writeAscii(pdf, String.format(Locale.ROOT, "%010d 00000 n \n", offsets.get(i)));
        }
        writeAscii(pdf, "trailer\n<< /Size " + (totalObjects + 1) + " /Root 1 0 R >>\n");
        writeAscii(pdf, "startxref\n" + xrefOffset + "\n%%EOF\n");
        return pdf.toByteArray();
    }

    private static List<PdfLine> wrapPdfLines(List<PdfLine> lines, int maxChars) {
        List<PdfLine> out = new ArrayList<>();
        for (PdfLine line : lines) {
            String ascii = toPdfAscii(line.text());
            if (ascii.length() <= maxChars) {
                out.add(new PdfLine(ascii, line.bold(), line.fontSize()));
                continue;
            }
            int idx = 0;
            while (idx < ascii.length()) {
                int end = Math.min(ascii.length(), idx + maxChars);
                out.add(new PdfLine(ascii.substring(idx, end), line.bold(), line.fontSize()));
                idx = end;
            }
        }
        return out;
    }

    private static String buildPdfPageStream(List<PdfLine> lines) {
        StringBuilder sb = new StringBuilder();
        sb.append("BT\n");
        int y = 795;
        for (PdfLine line : lines) {
            String font = line.bold() ? "/F2" : "/F1";
            sb.append(font).append(' ').append(line.fontSize()).append(" Tf\n");
            sb.append("1 0 0 1 42 ").append(y).append(" Tm (").append(escapePdfString(line.text())).append(") Tj\n");
            y -= 15;
        }
        sb.append("ET\n");
        return sb.toString();
    }

    private static void writeAscii(ByteArrayOutputStream out, String text) {
        out.writeBytes(text.getBytes(StandardCharsets.US_ASCII));
    }

    static String toPdfAscii(String input) {
        if (input == null || input.isEmpty()) {
            return "";
        }
        String replaced = input.replace('đ', 'd').replace('Đ', 'D');
        String decomposed = Normalizer.normalize(replaced, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        StringBuilder ascii = new StringBuilder(decomposed.length());
        for (int i = 0; i < decomposed.length(); i++) {
            char ch = decomposed.charAt(i);
            ascii.append((ch >= 32 && ch <= 126) ? ch : '?');
        }
        return ascii.toString();
    }

    private static String escapePdfString(String text) {
        return text.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)");
    }

    private static String escapeXml(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char ch = raw.charAt(i);
            switch (ch) {
                case '&' -> sb.append("&amp;");
                case '<' -> sb.append("&lt;");
                case '>' -> sb.append("&gt;");
                case '"' -> sb.append("&quot;");
                case '\'' -> sb.append("&apos;");
                default -> {
                    if (ch >= 32 || ch == '\t' || ch == '\n' || ch == '\r') {
                        sb.append(ch);
                    }
                }
            }
        }
        return sb.toString();
    }

    private static String toColRef(int zeroBasedIndex) {
        int n = zeroBasedIndex + 1;
        StringBuilder col = new StringBuilder();
        while (n > 0) {
            int rem = (n - 1) % 26;
            col.insert(0, (char) ('A' + rem));
            n = (n - 1) / 26;
        }
        return col.toString();
    }

    private static String sanitizeSheetName(String raw, int fallbackIndex) {
        if (raw == null || raw.isBlank()) {
            return "Sheet" + fallbackIndex;
        }
        String cleaned = raw.replaceAll("[\\[\\]:*?/\\\\]", "_").trim();
        if (cleaned.isEmpty()) {
            return "Sheet" + fallbackIndex;
        }
        return cleaned.length() > 31 ? cleaned.substring(0, 31) : cleaned;
    }

    private static String sanitizeSlug(String raw) {
        if (raw == null || raw.isBlank()) {
            return "report";
        }
        String ascii = toPdfAscii(raw).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-");
        String trimmed = ascii.replaceAll("(^-+|-+$)", "");
        return trimmed.isEmpty() ? "report" : trimmed;
    }
}
