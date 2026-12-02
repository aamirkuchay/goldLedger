package com.ledger.service;

import com.ledger.dto.LedgerSummaryDto;
import com.ledger.entity.LedgerEntry;
import com.ledger.entity.MovementType;
import com.ledger.entity.Product;
import com.ledger.entity.Shop;
import com.ledger.exception.BusinessException;
import com.ledger.repository.LedgerEntryRepository;
import com.ledger.repository.ProductRepository;
import com.ledger.repository.ShopRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

@Service
public class LedgerService {

    private static final LocalDate MIN = LocalDate.of(1900, 1, 1);
    private static final LocalDate MAX = LocalDate.of(9999, 12, 31);

    private final LedgerEntryRepository ledgerEntryRepository;
    private final ShopRepository shops;
    private final ProductRepository products;
    private final StockMovementService movements;

    public LedgerService(LedgerEntryRepository ledgerEntryRepository, ShopRepository shops,
                         ProductRepository products, StockMovementService movements) {
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.shops = shops;
        this.products = products;
        this.movements = movements;
    }

    /** ADD: save entry, deduct stock, log the sale. */
    @Transactional
    public LedgerEntry add(Long shopId, Long productId, LedgerEntry form, String username) {
        Shop shop = shops.findById(shopId).orElseThrow(() -> new BusinessException("Shop not found"));
        check(form, productId);

        int qty = form.getPieceQuantity();
        Product product = qty > 0 ? deduct(productId, qty) : null;

        LedgerEntry e = new LedgerEntry();
        e.setShop(shop);
        e.setCreatedBy(username);
        copy(e, form, product);
        LedgerEntry saved = ledgerEntryRepository.save(e);

        if (product != null) {
            movements.record(product, MovementType.SALE, -qty,
                    "Ledger entry #" + saved.getId() + " - " + shop.getName(), null);
        }
        return saved;
    }

    /** UPDATE: return the old pieces, take the new pieces, log both. */
    @Transactional
    public LedgerEntry update(Long id, Long productId, LedgerEntry form) {
        if (id == null) throw new BusinessException("Entry id is required");
        LedgerEntry e = ledgerEntryRepository.findById(id).orElseThrow(() -> new BusinessException("Entry not found"));
        check(form, productId);

        String ref = "Ledger entry #" + e.getId() + " - " + e.getShop().getName() + " (edited)";

        if (e.getProduct() != null && e.getPieceQuantity() > 0) {
            Product back = restore(e.getProduct().getId(), e.getPieceQuantity());
            movements.record(back, MovementType.SALE_REVERSAL, e.getPieceQuantity(), ref, null);
        }

        int qty = form.getPieceQuantity();
        Product product = qty > 0 ? deduct(productId, qty) : null;
        if (product != null) {
            movements.record(product, MovementType.SALE, -qty, ref, null);
        }

        copy(e, form, product);
        return e;
    }

    /** DELETE: return the pieces, log it, remove the entry. Returns shop id for the redirect. */
    @Transactional
    public Long delete(Long id) {
        LedgerEntry e = ledgerEntryRepository.findById(id).orElseThrow(() -> new BusinessException("Entry not found"));
        Long shopId = e.getShop().getId();

        if (e.getProduct() != null && e.getPieceQuantity() > 0) {
            Product back = restore(e.getProduct().getId(), e.getPieceQuantity());
            movements.record(back, MovementType.SALE_REVERSAL, e.getPieceQuantity(),
                    "Ledger entry #" + e.getId() + " - " + e.getShop().getName() + " (deleted)", null);
        }
        ledgerEntryRepository.delete(e);
        return shopId;
    }

    /** from / to are optional. Null means no limit on that side. */
//    @Transactional(readOnly = true)
//    public LedgerSummaryDto getSummary(LocalDate from, LocalDate to) {
//        if (from != null && to != null && from.isAfter(to))
//            throw new BusinessException("'From' date must not be after 'To' date");
//
//        LocalDate f = from == null ? MIN : from;
//        LocalDate t = to == null ? MAX : to;
//
//        LedgerSummaryDto dto = new LedgerSummaryDto();
//        dto.setFrom(from);
//        dto.setTo(to);
//        dto.setShopCount(shops.count());
//
//        List<Object[]> rows = ledgerEntryRepository.summaryBetween(f, t);
//        if (!rows.isEmpty()) {
//            Object[] r = rows.get(0);
//            dto.setBilled(money(r[0]));
//            dto.setReceived(money(r[1]));
//            dto.setCut(money(r[2]));
//            dto.setEntryCount(((Number) r[3]).longValue());
//        }
//        for (Object[] r : ledgerEntryRepository.shopTotalsBetween(f, t)) {
//            dto.getShops().add(new LedgerSummaryDto.ShopRow((String) r[0], money(r[1]), money(r[2]), money(r[3])));
//        }
//        return dto;
//    }

    /** from / to are optional. Null means no limit on that side. */
    @Transactional(readOnly = true)
    public LedgerSummaryDto getSummary(LocalDate from, LocalDate to) {
        if (from != null && to != null && from.isAfter(to))
            throw new BusinessException("'From' date must not be after 'To' date");

        LocalDate f = from == null ? MIN : from;
        LocalDate t = to == null ? MAX : to;

        // per-shop totals inside the period: shopId -> [billed, received, cut]
        Map<Long, BigDecimal[]> period = new HashMap<>();
        for (Object[] r : ledgerEntryRepository.shopTotalsBetween(f, t)) {
            period.put((Long) r[0], new BigDecimal[]{money(r[1]), money(r[2]), money(r[3])});
        }

        // per-shop (billed - received) before the From date: shopId -> net
        Map<Long, BigDecimal> before = new HashMap<>();
        if (from != null) {
            for (Object[] r : ledgerEntryRepository.shopNetBefore(from)) {
                before.put((Long) r[0], money(r[1]));
            }
        }

        LedgerSummaryDto dto = new LedgerSummaryDto();
        dto.setFrom(from);
        dto.setTo(to);
        dto.setShopCount(shops.count());

        List<Shop> allShops = new ArrayList<>(shops.findAll());
        allShops.sort(Comparator.comparing(Shop::getName, String.CASE_INSENSITIVE_ORDER));

        BigDecimal totOpening = BigDecimal.ZERO;
        for (Shop s : allShops) {
            BigDecimal pending = money(s.getOpeningPending());
            BigDecimal opening = pending.add(before.getOrDefault(s.getId(), BigDecimal.ZERO));
            BigDecimal[] p = period.getOrDefault(s.getId(),
                    new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO});

            totOpening = totOpening.add(opening);   // every shop counts, even with no entries

            // list a shop if it has entries in the period or carries a balance
            boolean active = period.containsKey(s.getId()) || opening.signum() != 0;
            if (active) {
                dto.getShops().add(new LedgerSummaryDto.ShopRow(s.getName(), opening, p[0], p[1], p[2]));
            }
        }
        dto.setOpening(totOpening);

        List<Object[]> rows = ledgerEntryRepository.summaryBetween(f, t);
        if (!rows.isEmpty()) {
            Object[] r = rows.get(0);
            dto.setBilled(money(r[0]));
            dto.setReceived(money(r[1]));
            dto.setCut(money(r[2]));
            dto.setEntryCount(((Number) r[3]).longValue());
        }
        return dto;
    }

    private static BigDecimal money(Object v) {
        BigDecimal b = v == null ? BigDecimal.ZERO : new BigDecimal(v.toString());
        return b.setScale(2, RoundingMode.HALF_UP);
    }

    // ---------------- helpers ----------------

//    private static BigDecimal money(Object v) {
//        BigDecimal b = v == null ? BigDecimal.ZERO : new BigDecimal(v.toString());
//        return b.setScale(2, RoundingMode.HALF_UP);
//    }

    private Product deduct(Long productId, int qty) {
        Product p = products.findByIdForUpdate(productId)
                .orElseThrow(() -> new BusinessException("Inventory item not found"));
        if (p.getQuantity() < qty) {
            throw new BusinessException("Not enough stock for " + p.getName()
                    + ": available " + p.getQuantity() + ", needed " + qty);
        }
        p.setQuantity(p.getQuantity() - qty);
        return p;
    }

    private Product restore(Long productId, int qty) {
        Product p = products.findByIdForUpdate(productId)
                .orElseThrow(() -> new BusinessException("Inventory item not found"));
        p.setQuantity(p.getQuantity() + qty);
        return p;
    }

    private void check(LedgerEntry f, Long productId) {
        if (f.getEntryDate() == null) throw new BusinessException("Date is required");
        if (f.getRatePerPiece() == null) f.setRatePerPiece(BigDecimal.ZERO);
        if (f.getPersonalCut() == null) f.setPersonalCut(BigDecimal.ZERO);
        if (f.getPaymentReceived() == null) f.setPaymentReceived(BigDecimal.ZERO);

        if (f.getPieceQuantity() < 0 || f.getRatePerPiece().signum() < 0
                || f.getPersonalCut().signum() < 0 || f.getPaymentReceived().signum() < 0)
            throw new BusinessException("Quantity, rate, cut and payment cannot be negative");
        if (f.getPieceQuantity() == 0 && f.getPaymentReceived().signum() == 0)
            throw new BusinessException("Enter piece quantity, payment received, or both");
        if (f.getPieceQuantity() > 0 && productId == null)
            throw new BusinessException("Select an inventory item for the pieces");
    }

    private void copy(LedgerEntry e, LedgerEntry f, Product product) {
        e.setEntryDate(f.getEntryDate());
        e.setDescription(f.getDescription() == null || f.getDescription().isBlank() ? null : f.getDescription().trim());
        e.setRatePerPiece(f.getRatePerPiece().setScale(2, RoundingMode.HALF_UP));
        e.setPersonalCut(f.getPersonalCut().setScale(2, RoundingMode.HALF_UP));
        e.setPieceQuantity(f.getPieceQuantity());
        e.setPaymentReceived(f.getPaymentReceived().setScale(2, RoundingMode.HALF_UP));
        e.setProduct(product);   // subtotal is calculated by the entity: (rate + cut) x pieces
    }
}



















//package com.ledger.service;
//
//import com.ledger.dto.LedgerSummaryDto;
//import com.ledger.entity.LedgerEntry;
//import com.ledger.entity.Product;
//import com.ledger.entity.Shop;
//import com.ledger.exception.BusinessException;
//import com.ledger.repository.LedgerEntryRepository;
//import com.ledger.repository.ProductRepository;
//import com.ledger.repository.ShopRepository;
//import org.springframework.stereotype.Service;
//import org.springframework.transaction.annotation.Transactional;
//
//import java.math.BigDecimal;
//import java.math.RoundingMode;
//import java.time.LocalDate;
//import java.util.List;
//
//@Service
//public class LedgerService {
//
//    private static final LocalDate MIN = LocalDate.of(1900, 1, 1);
//    private static final LocalDate MAX = LocalDate.of(9999, 12, 31);
//
//    private final LedgerEntryRepository ledgerEntryRepository;
//    private final ShopRepository shops;
//    private final ProductRepository products;
//
//    public LedgerService(LedgerEntryRepository ledgerEntryRepository, ShopRepository shops, ProductRepository products) {
//        this.ledgerEntryRepository = ledgerEntryRepository;
//        this.shops = shops;
//        this.products = products;
//    }
//
//    /** ADD: save entry + deduct stock. */
//    @Transactional
//    public LedgerEntry add(Long shopId, Long productId, LedgerEntry form, String username) {
//        Shop shop = shops.findById(shopId).orElseThrow(() -> new BusinessException("Shop not found"));
//        check(form, productId);
//
//        Product product = form.getPieceQuantity() > 0 ? deduct(productId, form.getPieceQuantity()) : null;
//
//        LedgerEntry e = new LedgerEntry();
//        e.setShop(shop);
//        e.setCreatedBy(username);
//        copy(e, form, product);
//        return ledgerEntryRepository.save(e);
//    }
//
//    /** UPDATE: give old pieces back, then take the new pieces. */
//    @Transactional
//    public LedgerEntry update(Long id, Long productId, LedgerEntry form) {
//        if (id == null) throw new BusinessException("Entry id is required");
//        LedgerEntry e = ledgerEntryRepository.findById(id).orElseThrow(() -> new BusinessException("Entry not found"));
//        check(form, productId);
//
//        if (e.getProduct() != null && e.getPieceQuantity() > 0) {
//            restore(e.getProduct().getId(), e.getPieceQuantity());
//        }
//        Product product = form.getPieceQuantity() > 0 ? deduct(productId, form.getPieceQuantity()) : null;
//
//        copy(e, form, product);
//        return e;
//    }
//
//    /** DELETE: give pieces back, remove entry. Returns the shop id for the redirect. */
//    @Transactional
//    public Long delete(Long id) {
//        LedgerEntry e = ledgerEntryRepository.findById(id).orElseThrow(() -> new BusinessException("Entry not found"));
//        Long shopId = e.getShop().getId();
//        if (e.getProduct() != null && e.getPieceQuantity() > 0) {
//            restore(e.getProduct().getId(), e.getPieceQuantity());
//        }
//        ledgerEntryRepository.delete(e);
//        return shopId;
//    }
//
//
//
//
//
//    /** from / to are optional. Null means no limit on that side. */
//    @Transactional(readOnly = true)
//    public LedgerSummaryDto getSummary(LocalDate from, LocalDate to) {
//        if (from != null && to != null && from.isAfter(to))
//            throw new BusinessException("'From' date must not be after 'To' date");
//
//        LocalDate f = from == null ? MIN : from;
//        LocalDate t = to == null ? MAX : to;
//
//        LedgerSummaryDto dto = new LedgerSummaryDto();
//        dto.setFrom(from);
//        dto.setTo(to);
//        dto.setShopCount(shops.count());
//
//        List<Object[]> rows = ledgerEntryRepository.summaryBetween(f, t);
//        if (!rows.isEmpty()) {
//            Object[] r = rows.get(0);
//            dto.setBilled(money(r[0]));
//            dto.setReceived(money(r[1]));
//            dto.setCut(money(r[2]));
//            dto.setEntryCount(((Number) r[3]).longValue());
//        }
//
//        for (Object[] r : ledgerEntryRepository.shopTotalsBetween(f, t)) {
//            dto.getShops().add(new LedgerSummaryDto.ShopRow((String) r[0], money(r[1]), money(r[2]), money(r[3])));
//        }
//        return dto;
//    }
//
//    private static BigDecimal money(Object v) {
//        BigDecimal b = v == null ? BigDecimal.ZERO : new BigDecimal(v.toString());
//        return b.setScale(2, RoundingMode.HALF_UP);
//    }
//
//
//
//
//
//
//
//
//
//
//
//
//    // ---------------- helpers ----------------
//
//    private Product deduct(Long productId, int qty) {
//        Product p = products.findByIdForUpdate(productId)
//                .orElseThrow(() -> new BusinessException("Inventory item not found"));
//        if (p.getQuantity() < qty) {
//            throw new BusinessException("Not enough stock for " + p.getName()
//                    + ": available " + p.getQuantity() + ", needed " + qty);
//        }
//        p.setQuantity(p.getQuantity() - qty);
//        return p;
//    }
//
//    private void restore(Long productId, int qty) {
//        Product p = products.findByIdForUpdate(productId)
//                .orElseThrow(() -> new BusinessException("Inventory item not found"));
//        p.setQuantity(p.getQuantity() + qty);
//    }
//
//    private void check(LedgerEntry f, Long productId) {
//        if (f.getEntryDate() == null) throw new BusinessException("Date is required");
//        if (f.getRatePerPiece() == null) f.setRatePerPiece(BigDecimal.ZERO);
//        if (f.getPersonalCut() == null) f.setPersonalCut(BigDecimal.ZERO);
//        if (f.getPaymentReceived() == null) f.setPaymentReceived(BigDecimal.ZERO);
//
//        if (f.getPieceQuantity() < 0 || f.getRatePerPiece().signum() < 0
//                || f.getPersonalCut().signum() < 0 || f.getPaymentReceived().signum() < 0)
//            throw new BusinessException("Quantity, rate, cut and payment cannot be negative");
//        if (f.getPieceQuantity() == 0 && f.getPaymentReceived().signum() == 0)
//            throw new BusinessException("Enter piece quantity, payment received, or both");
//        if (f.getPieceQuantity() > 0 && productId == null)
//            throw new BusinessException("Select an inventory item for the pieces");
//    }
//
//    private void copy(LedgerEntry e, LedgerEntry f, Product product) {
//        e.setEntryDate(f.getEntryDate());
//        e.setDescription(f.getDescription() == null || f.getDescription().isBlank() ? null : f.getDescription().trim());
//        e.setRatePerPiece(f.getRatePerPiece().setScale(2, RoundingMode.HALF_UP));
//        e.setPersonalCut(f.getPersonalCut().setScale(2, RoundingMode.HALF_UP));
//        e.setPieceQuantity(f.getPieceQuantity());
//        e.setPaymentReceived(f.getPaymentReceived().setScale(2, RoundingMode.HALF_UP));
//        e.setProduct(product);   // subtotal is calculated by the entity: (rate + cut) x pieces
//    }
//}