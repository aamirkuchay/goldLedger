package com.ledger.service;

import com.ledger.dto.LedgerReportDto;
import com.ledger.dto.LedgerReportDto.*;
import com.ledger.dto.ShopEntriesDto;
import com.ledger.dto.ShopSummary;
import com.ledger.entity.LedgerEntry;
import com.ledger.exception.BusinessException;
import com.ledger.repository.LedgerEntryRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

@Service
public class ReportService {

    private static final LocalDate MIN = LocalDate.of(1900, 1, 1);
    private static final LocalDate MAX = LocalDate.of(9999, 12, 31);
    private static final int DEFAULT_SIZE = 15;
    private static final int MAX_SIZE = 100;

    private final LedgerEntryRepository entries;

    public ReportService(LedgerEntryRepository entries) {
        this.entries = entries;
    }

    /* ====================================================================
       Main page: list of shops (accordion headers) + grand totals
       ==================================================================== */

    @Transactional(readOnly = true)
    public LedgerReportDto search(String shop, LocalDate from, LocalDate to) {
        if (from != null && to != null && from.isAfter(to))
            throw new BusinessException("'from' date must not be after 'to' date");

        String term = shop == null ? "" : shop.trim();
        String pattern = "%" + escapeLike(term.toLowerCase()) + "%";
        LocalDate f = from == null ? MIN : from;
        LocalDate t = to == null ? MAX : to;

        List<ShopSummary> shops = entries.listShops(pattern, f, t);

        LedgerReportDto dto = new LedgerReportDto();
        dto.setFilter(new Filter(term.isEmpty() ? null : term,
                from == null ? null : from.toString(),
                to == null ? null : to.toString()));
        dto.setShops(shops);

        List<Object[]> rows = entries.reportTotals(pattern, f, t);
        BigDecimal billed = BigDecimal.ZERO, received = BigDecimal.ZERO, cut = BigDecimal.ZERO;
        long shopCount = 0;
        if (!rows.isEmpty()) {
            Object[] r = rows.get(0);
            billed   = money(r[0]);
            received = money(r[1]);
            cut      = money(r[2]);
            shopCount = ((Number) r[3]).longValue();
        }

        /* Opening pending = sum over the matching shops (or all shops when no filter) */
        BigDecimal openingPending = shops.stream()
                .map(s -> s.getOpeningPending() == null ? BigDecimal.ZERO : s.getOpeningPending())
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        long entryCount = shops.stream().mapToLong(ShopSummary::getEntryCount).sum();
        dto.setTotals(new Totals(billed, received, cut, openingPending, shopCount, entryCount));
        return dto;
    }

    /* ====================================================================
       AJAX: one shop's paged entries
       ==================================================================== */

    @Transactional(readOnly = true)
    public ShopEntriesDto loadShopEntries(Long shopId,
                                          LocalDate from, LocalDate to,
                                          Integer page, Integer size) {
        int p = page == null ? 0 : Math.max(page, 0);
        int s = size == null ? DEFAULT_SIZE : Math.max(1, Math.min(size, MAX_SIZE));
        LocalDate f = from == null ? MIN : from;
        LocalDate t = to == null ? MAX : to;

        Pageable pageable = PageRequest.of(p, s,
                Sort.by(Sort.Order.asc("entryDate"), Sort.Order.asc("id")));

        Page<LedgerEntry> result = entries.searchShopEntries(shopId, f, t, pageable);

        ShopEntriesDto dto = new ShopEntriesDto();

        // Shop info + opening pending
        BigDecimal opening = BigDecimal.ZERO;
        if (!result.getContent().isEmpty()) {
            LedgerEntry first = result.getContent().get(0);
            dto.setShopId(first.getShop().getId());
            dto.setShopName(first.getShop().getName());
            dto.setShopAddress(first.getShop().getAddress());
            opening = nullSafe(first.getShop().getOpeningPending());
        } else {
            dto.setShopId(shopId);
            // still need openingPending even with no rows on this page
            opening = entries.findOpeningPendingByShopId(shopId);  // see repo helper below
        }

        // Net of all rows BEFORE this page (opening + prior billed - prior received)
        BigDecimal priorNet = p == 0
                ? BigDecimal.ZERO
                : nullSafe(entries.sumNetBefore(shopId, f, t, pageable.getOffset()));

        BigDecimal running = opening.add(priorNet);

        // Per-page totals + running balance per row
        BigDecimal billed = BigDecimal.ZERO, received = BigDecimal.ZERO, cut = BigDecimal.ZERO;
        for (LedgerEntry e : result.getContent()) {
            BigDecimal sub = nullSafe(e.getSubtotal());
            BigDecimal pay = nullSafe(e.getPaymentReceived());

            running = running.add(sub).subtract(pay);

            Row row = toRow(e);
            row.setBalanceDue(running);          // <-- includes openingPending + all prior rows
            dto.getEntries().add(row);

            billed   = billed.add(sub);
            received = received.add(pay);
            cut      = cut.add(nullSafe(e.getPersonalCut()));
        }

        dto.setPage(result.getNumber());
        dto.setSize(result.getSize());
        dto.setTotalPages(result.getTotalPages());
        dto.setTotalElements(result.getTotalElements());
        dto.setFirst(result.isFirst());
        dto.setLast(result.isLast());

        dto.setOpeningPending(opening);
        dto.setBilled(billed);
        dto.setReceived(received);
        dto.setCut(cut);
        dto.setNet(billed.subtract(received));
        // Shop-level closing balance = opening + billed(all) - received(all), NOT page-only:
        dto.setBalance(opening.add(nullSafe(entries.sumNetForShop(shopId, f, t))));
        return dto;
    }

    /* ============================ helpers ============================ */

    private Row toRow(LedgerEntry e) {
        return new Row(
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
    }

    private static BigDecimal nullSafe(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    private static String escapeLike(String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private static BigDecimal money(Object v) {
        BigDecimal b = v == null ? BigDecimal.ZERO : new BigDecimal(v.toString());
        return b.setScale(2, RoundingMode.HALF_UP);
    }







}