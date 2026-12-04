package com.ledger.controller;

import com.ledger.dto.LedgerReportDto;
import com.ledger.dto.ShopEntriesDto;
import com.ledger.exception.BusinessException;
import com.ledger.repository.ShopRepository;
import com.ledger.service.LedgerExcelService;
import com.ledger.service.ReportService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Controller
@RequestMapping("/reports")
public class ReportController {

    @Autowired
    ReportService reportService;
    @Autowired
    ShopRepository shopRepository;
    @Autowired
    LedgerExcelService ledgerExcelService;

    /**
     * Full page: list of matching shops (accordion headers) + grand totals.
     */
    @GetMapping("/view")
    public String report(@RequestParam(required = false) String shop,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                         @RequestParam(defaultValue = "15") int size,
                         Model model) {

        LedgerReportDto report;
        try {
            report = reportService.search(shop, from, to);
        } catch (BusinessException e) {
            model.addAttribute("fail", e.getMessage());
            from = null;
            to = null;
            report = reportService.search(shop, null, null);
        }

        model.addAttribute("report", report);
        model.addAttribute("shop", shop == null ? "" : shop.trim());
        model.addAttribute("from", from);
        model.addAttribute("to", to);
        model.addAttribute("size", size);
        model.addAttribute("shops", shopRepository.findAll(Sort.by("name")));  // <-- add
        return "report/reportView";
    }

    /**
     * AJAX: one shop's paged entries. Returns a Thymeleaf fragment.
     */
    @GetMapping("/shop/{shopId}/entries")
    public String shopEntries(@PathVariable Long shopId,
                              @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                              @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                              @RequestParam(required = false) BigDecimal opening,
                              @RequestParam(defaultValue = "0") int page,
                              @RequestParam(defaultValue = "15") int size,
                              Model model) {
        ShopEntriesDto s = reportService.loadShopEntries(shopId, from, to, page, size);
        // stamp the opening (from the summary) and derive balance
        BigDecimal op = opening == null ? BigDecimal.ZERO : opening;
        s.setOpeningPending(op);
        s.setBalance(op.add(s.getBilled()).subtract(s.getReceived()));
        model.addAttribute("s", s);
        model.addAttribute("fromParam", from == null ? "" : from.toString());
        model.addAttribute("toParam", to == null ? "" : to.toString());
        return "report/fragments :: shopEntries";
    }


    @GetMapping("/export/excel")
    @ResponseBody
    public ResponseEntity<byte[]> exportExcel(
            @RequestParam(required = false) String shop,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) throws Exception {

        byte[] bytes = ledgerExcelService.exportExcel(shop, from, to);

        String fileName = "ledger-report-" + LocalDate.now() + ".xlsx";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(fileName).build().toString())
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .contentLength(bytes.length)
                .body(bytes);
    }
}