package com.finsync;

import com.finsync.dto.ReportDtos.CategoryBreakdownItem;
import com.finsync.dto.ReportDtos.CurrencyCashflowReport;
import com.finsync.dto.ReportDtos.DailyCashflowPoint;
import com.finsync.dto.ReportDtos.ExportedReportFile;
import com.finsync.dto.ReportDtos.GroupExpenseSummaryReportResponse;
import com.finsync.dto.ReportDtos.GroupMemberReportItem;
import com.finsync.dto.ReportDtos.PersonalCashflowReportResponse;
import com.finsync.dto.ReportExportFormat;
import com.finsync.entity.enums.CurrencyCode;
import com.finsync.entity.enums.GroupMemberStatus;
import com.finsync.exception.ApiException;
import com.finsync.service.impl.ReportAnalyticsMath;
import com.finsync.service.impl.ReportExportSupport;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.*;

class ReportAnalyticsAndExportTests {

    @Test
    void computesGrowthPercentWithNullOnZeroBaselineAndSharePercentages() {
        assertNull(ReportAnalyticsMath.computeGrowthPercent(new BigDecimal("500000.00"), BigDecimal.ZERO));
        assertNull(ReportAnalyticsMath.computeGrowthPercent(BigDecimal.ZERO, null));
        assertEquals("50.00",
                ReportAnalyticsMath.computeGrowthPercent(new BigDecimal("150000.00"), new BigDecimal("100000.00")));
        assertEquals("-25.00",
                ReportAnalyticsMath.computeGrowthPercent(new BigDecimal("75.00"), new BigDecimal("100.00")));
        assertEquals("33.33",
                ReportAnalyticsMath.computeSharePercent(new BigDecimal("100.00"), new BigDecimal("300.00")));
        assertEquals("0.00",
                ReportAnalyticsMath.computeSharePercent(BigDecimal.ZERO, BigDecimal.ZERO));
    }

    @Test
    void validatesDateRangesAndYearMonthInputs() {
        assertEquals(YearMonth.of(2026, 12), ReportAnalyticsMath.parseYearMonth("2026-12"));
        assertThrows(ApiException.class, () -> ReportAnalyticsMath.parseYearMonth("12-2026"));
        assertThrows(ApiException.class, () -> ReportAnalyticsMath.validateDateRange(
                LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 1), true));
        assertThrows(ApiException.class, () -> ReportAnalyticsMath.validateDateRange(null, LocalDate.now(), true));
        assertDoesNotThrow(() -> ReportAnalyticsMath.validateDateRange(null, null, false));
    }

    @Test
    void exportsValidOoxmlXlsxWithXmlEscapingAndRequiredEntries() throws Exception {
        var personalReport = samplePersonalReport("Ăn uống & Giải trí <VIP>");
        ExportedReportFile file = ReportExportSupport.exportPersonalCashflow(personalReport, ReportExportFormat.EXCEL);

        assertTrue(file.filename().endsWith(".xlsx"));
        assertEquals(ReportExportSupport.EXCEL_CONTENT_TYPE, file.contentType());
        assertTrue(file.content().length > 100);
        assertEquals('P', (char) file.content()[0]);
        assertEquals('K', (char) file.content()[1]);

        Map<String, byte[]> entries = new HashMap<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(file.content()))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                entries.put(entry.getName(), zip.readAllBytes());
            }
        }
        assertTrue(entries.containsKey("[Content_Types].xml"));
        assertTrue(entries.containsKey("_rels/.rels"));
        assertTrue(entries.containsKey("xl/workbook.xml"));
        assertTrue(entries.containsKey("xl/_rels/workbook.xml.rels"));
        assertTrue(entries.containsKey("xl/styles.xml"));
        assertTrue(entries.containsKey("xl/worksheets/sheet1.xml"));
        assertTrue(entries.containsKey("xl/worksheets/sheet2.xml"));
        assertTrue(entries.containsKey("xl/worksheets/sheet3.xml"));

        DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
        dbf.setNamespaceAware(true);
        for (Map.Entry<String, byte[]> e : entries.entrySet()) {
            Document doc = dbf.newDocumentBuilder().parse(new ByteArrayInputStream(e.getValue()));
            assertNotNull(doc.getDocumentElement(), "Invalid XML in " + e.getKey());
        }
        String categoriesXml = new String(entries.get("xl/worksheets/sheet2.xml"), StandardCharsets.UTF_8);
        assertTrue(categoriesXml.contains("Ăn uống &amp; Giải trí &lt;VIP&gt;"));
    }

    @Test
    void exportsValidMultiPagePdfAndSanitizesVietnameseDiacritics() {
        List<CategoryBreakdownItem> manyCategories = new ArrayList<>();
        for (int i = 1; i <= 60; i++) {
            manyCategories.add(new CategoryBreakdownItem(
                    UUID.randomUUID(), "Đà Lạt Expense #" + i + " (Chi phí)", "violet", "food",
                    "100000.00", "1.67", 1));
        }
        var groupReport = new GroupExpenseSummaryReportResponse(
                UUID.randomUUID(),
                "Đà Lạt 2026 & Friends",
                CurrencyCode.VND,
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 5),
                "6000000.00",
                "4000000.00",
                "2000000.00",
                60,
                "2500000.00",
                "0.00",
                "500000.00",
                "1000000.00",
                1,
                manyCategories,
                List.of(new GroupMemberReportItem(
                        UUID.randomUUID(), "Nguyễn Văn Đạt", GroupMemberStatus.ACTIVE, false,
                        "4000000.00", "3000000.00", "2500000.00", "0.00", "0.00", "1000000.00", "0.00"))
        );

        ExportedReportFile file = ReportExportSupport.exportGroupSummary(groupReport, ReportExportFormat.PDF);
        assertTrue(file.filename().endsWith(".pdf"));
        assertEquals(ReportExportSupport.PDF_CONTENT_TYPE, file.contentType());

        String pdfText = new String(file.content(), StandardCharsets.US_ASCII);
        assertTrue(pdfText.startsWith("%PDF-1.4\n"));
        assertTrue(pdfText.contains("/Count 2"));
        assertTrue(pdfText.contains("Da Lat Expense #1 \\(Chi phi\\)"));
        assertTrue(pdfText.contains("Nguyen Van Dat"));
        assertTrue(pdfText.contains("xref\n"));
        assertTrue(pdfText.contains("startxref\n"));
        assertTrue(pdfText.endsWith("%%EOF\n"));
    }

    private static PersonalCashflowReportResponse samplePersonalReport(String categoryName) {
        var vndReport = new CurrencyCashflowReport(
                CurrencyCode.VND,
                "5000000.00",
                "1200000.00",
                "3800000.00",
                2,
                List.of(new CategoryBreakdownItem(
                        UUID.randomUUID(), categoryName, "violet", "food",
                        "1200000.00", "100.00", 1)),
                List.of(new CategoryBreakdownItem(
                        UUID.randomUUID(), "Salary", "green", "salary",
                        "5000000.00", "100.00", 1)),
                List.of(new DailyCashflowPoint(
                        LocalDate.of(2026, 12, 1), "5000000.00", "1200000.00", "3800000.00"))
        );
        return new PersonalCashflowReportResponse(
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 31),
                List.of(vndReport)
        );
    }
}
