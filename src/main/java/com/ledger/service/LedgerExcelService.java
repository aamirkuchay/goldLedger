package com.ledger.service;

import com.ledger.dto.LedgerReportDto;
import com.ledger.dto.LedgerReportDto.Row;
import com.ledger.dto.ShopLedgerExcelDto;
import com.ledger.dto.ShopSummary;
import com.ledger.entity.LedgerEntry;
import com.ledger.repository.LedgerEntryRepository;
import net.sf.jasperreports.engine.*;
import net.sf.jasperreports.engine.data.JRBeanCollectionDataSource;
import net.sf.jasperreports.engine.export.ooxml.JRXlsxExporter;
import net.sf.jasperreports.engine.util.JRLoader;
import net.sf.jasperreports.export.SimpleExporterInput;
import net.sf.jasperreports.export.SimpleOutputStreamExporterOutput;
import net.sf.jasperreports.export.SimpleXlsxReportConfiguration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class LedgerExcelService {

    private static final LocalDate MIN = LocalDate.of(1900, 1, 1);
    private static final LocalDate MAX = LocalDate.of(9999, 12, 31);

    private final ReportService reportService;
    private final LedgerEntryRepository entries;

    public LedgerExcelService(ReportService reportService, LedgerEntryRepository entries) {
        this.reportService = reportService;
        this.entries = entries;
    }

    @Transactional(readOnly = true)
    public byte[] exportExcel(String shop, LocalDate from, LocalDate to) throws IOException, JRException {

        /* Same search as the screen: shop summaries + grand totals */
        LedgerReportDto report = reportService.search(shop, from, to);

        LocalDate f = from == null ? MIN : from;
        LocalDate t = to == null ? MAX : to;

        /* ---------- nested data: one item per shop, each with all its entries ---------- */
        List<ShopLedgerExcelDto> nestedData = new ArrayList<>();

        for (ShopSummary s : report.getShops()) {
            BigDecimal running = s.getOpeningPending() == null ? BigDecimal.ZERO : s.getOpeningPending();

            List<Row> rows = new ArrayList<>();
            for (LedgerEntry e : entries.findLedger(s.getShopId(), f, t)) {
                BigDecimal sub = e.getSubtotal() == null ? BigDecimal.ZERO : e.getSubtotal();
                BigDecimal pay = e.getPaymentReceived() == null ? BigDecimal.ZERO : e.getPaymentReceived();
                running = running.add(sub).subtract(pay);

                Row row = new Row(
                        e.getId(),
                        e.getShop().getId(), e.getShop().getName(), e.getShop().getAddress(),
                        e.getEntryDate().toString(),
                        e.getDescription(),
                        e.getProduct() == null ? null : e.getProduct().getId(),
                        e.getProduct() == null ? null : e.getProduct().getName(),
                        e.getPieceQuantity(),
                        e.getRatePerPiece(), e.getPersonalCut(), e.getCutTotal(),
                        e.getSubtotal(), e.getPaymentReceived(),
                        e.getCreatedBy());
                row.setBalanceDue(running);
                rows.add(row);
            }
            nestedData.add(new ShopLedgerExcelDto(s.getShopName(), s.getShopAddress(), rows));
        }

        JRBeanCollectionDataSource mainDataSource = new JRBeanCollectionDataSource(nestedData);

        /* ---------- load compiled reports ---------- */
        JasperReport mainReport;
        JasperReport subReport;
        try (InputStream mainStream = new ClassPathResource("jrxmlTemplate/LedgerShop.jasper").getInputStream();
             InputStream subStream  = new ClassPathResource("jrxmlTemplate/LedgerShopEntries.jasper").getInputStream()) {
            mainReport = (JasperReport) JRLoader.loadObject(mainStream);
            subReport  = (JasperReport) JRLoader.loadObject(subStream);
        }

        /* ---------- parameters ---------- */
        LedgerReportDto.Totals totals = report.getTotals();
        Map<String, Object> params = new HashMap<>();
        params.put("ledgerSubReport", subReport);
        params.put("totalOpening",  totals.getOpeningPending());
        params.put("totalBilled",   totals.getBilled());
        params.put("totalReceived", totals.getReceived());
        params.put("totalClosing",  totals.getClosingBalance());

        /* ---------- fill + export to XLSX ---------- */
        JasperPrint print = JasperFillManager.fillReport(mainReport, params, mainDataSource);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        JRXlsxExporter exporter = new JRXlsxExporter();
        exporter.setExporterInput(new SimpleExporterInput(print));
        exporter.setExporterOutput(new SimpleOutputStreamExporterOutput(out));

        SimpleXlsxReportConfiguration cfg = new SimpleXlsxReportConfiguration();
        cfg.setOnePagePerSheet(false);
        cfg.setDetectCellType(true);
        cfg.setRemoveEmptySpaceBetweenRows(true);
        cfg.setRemoveEmptySpaceBetweenColumns(true);
        cfg.setWhitePageBackground(false);
        cfg.setSheetNames(new String[]{"Ledger Report"});
        exporter.setConfiguration(cfg);

        exporter.exportReport();
        return out.toByteArray();
    }
}