package com.ledger.service;

import com.ledger.dto.DaybookDto;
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
    private final StockMovementService stockMovementService;

    public LedgerService(LedgerEntryRepository ledgerEntryRepository, ShopRepository shops,
                         ProductRepository products, StockMovementService stockMovementService) {
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.shops = shops;
        this.products = products;
        this.stockMovementService = stockMovementService;
    }

    // =====================================================================
    //  ADD / UPDATE / DELETE
    // =====================================================================

    /** ADD: save the entry; take only the RECEIVED pieces out of stock. */
    @Transactional
    public LedgerEntry add(Long shopId, Long productId, LedgerEntry form, String username) {
        Shop shop = shops.findById(shopId).orElseThrow(() -> new BusinessException("Shop not found"));
        check(form, productId);

        int ordered = form.getPieceQuantity();
        int received = ordered > 0 ? form.getPiecesReceived() : 0;

        Product product = ordered > 0 ? lock(productId) : null;
        if (product != null && received > 0) take(product, received);   // fails if stock is too low

        LedgerEntry e = new LedgerEntry();
        e.setShop(shop);
        e.setCreatedBy(username);
        copy(e, form, product);
        LedgerEntry saved = ledgerEntryRepository.save(e);

        if (product != null && received > 0) {
            stockMovementService.record(product, MovementType.SALE, -received,
                    "Ledger entry #" + saved.getId() + " - " + shop.getName()
                            + " (received " + received + " of " + ordered + ")", null);
        }
        return saved;
    }

    /** UPDATE: move only the change in received pieces. No change = no stock history row. */
    @Transactional
    public LedgerEntry update(Long id, Long productId, LedgerEntry form) {
        if (id == null) throw new BusinessException("Entry id is required");
        LedgerEntry e = ledgerEntryRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Entry not found"));
        check(form, productId);

        Long newProductId = form.getPieceQuantity() > 0 ? productId : null;
        int newReceived = newProductId == null ? 0 : form.getPiecesReceived();

        Product oldProduct = e.getProduct();
        int oldReceived = oldProduct == null ? 0 : e.getPiecesReceived();   // what was taken from stock before

        String ref = "Ledger entry #" + e.getId() + " - " + e.getShop().getName() + " (edited)";

        Product product;
        if (oldProduct != null && oldProduct.getId().equals(newProductId)) {
            // same item: move only the difference
            product = move(newProductId, newReceived - oldReceived, ref);
        } else {
            // item changed (or removed): give the old item its pieces back, take from the new one
            if (oldProduct != null && oldReceived > 0) move(oldProduct.getId(), -oldReceived, ref);
            product = newProductId == null ? null : move(newProductId, newReceived, ref);
        }

        copy(e, form, product);
        return e;
    }

    /** DELETE: give back only what had been received, then remove the entry. */
    @Transactional
    public Long delete(Long id) {
        LedgerEntry e = ledgerEntryRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Entry not found"));
        Long shopId = e.getShop().getId();

        if (e.getProduct() != null && e.getPiecesReceived() > 0) {
            move(e.getProduct().getId(), -e.getPiecesReceived(),
                    "Ledger entry #" + e.getId() + " - " + e.getShop().getName() + " (deleted)");
        }
        ledgerEntryRepository.delete(e);
        return shopId;
    }

    // =====================================================================
    //  SUMMARY
    // =====================================================================

    /** from / to are optional. Null means no limit on that side. */
    @Transactional(readOnly = true)
    public LedgerSummaryDto getSummary(LocalDate from, LocalDate to) {
        if (from != null && to != null && from.isAfter(to))
            throw new BusinessException("'From' date must not be after 'To' date");

        LocalDate f = from == null ? MIN : from;
        LocalDate t = to == null ? MAX : to;

        // per-shop totals inside the period: shopId -> [billed, received, cut]
        Map<Long, BigDecimal[]> period = new HashMap<>();
        Map<Long, long[]> pieces = new HashMap<>();   // shopId -> [ordered, received]
        for (Object[] r : ledgerEntryRepository.shopTotalsBetween(f, t)) {
            Long id = (Long) r[0];
            period.put(id, new BigDecimal[]{money(r[1]), money(r[2]), money(r[3])});
            pieces.put(id, new long[]{num(r[4]), num(r[5])});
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
            long[] pc = pieces.getOrDefault(s.getId(), new long[]{0, 0});

            totOpening = totOpening.add(opening);   // every shop counts, even with no entries

            // list a shop if it has entries in the period or carries a balance
            boolean active = period.containsKey(s.getId()) || opening.signum() != 0;
            if (active) {
                dto.getShops().add(new LedgerSummaryDto.ShopRow(
                        s.getName(), opening, p[0], p[1], p[2], pc[0], pc[1]));
            }
        }
        dto.setOpening(totOpening);

        List<Object[]> rows = ledgerEntryRepository.summaryBetween(f, t);
        if (!rows.isEmpty()) {
            Object[] r = rows.get(0);
            dto.setBilled(money(r[0]));
            dto.setReceived(money(r[1]));
            dto.setCut(money(r[2]));
            dto.setEntryCount(num(r[3]));
            long ordered = num(r[4]);
            long receivedPcs = num(r[5]);
            dto.setOrderedPieces(ordered);
            dto.setReceivedPieces(receivedPcs);
            dto.setPendingPieces(ordered - receivedPcs);
        }
        return dto;
    }

    // =====================================================================
    //  DAYBOOK
    // =====================================================================

    /** Daybook: totals of ALL shops for one day. date = null means today. */
    @Transactional(readOnly = true)
    public DaybookDto getDaybook(LocalDate date) {
        LocalDate day = date == null ? LocalDate.now() : date;

        DaybookDto dto = new DaybookDto();
        dto.setDate(day);
        dto.setToday(day.equals(LocalDate.now()));

        // [billed, received, cut, entryCount, orderedPieces, receivedPieces]
        List<Object[]> rows = ledgerEntryRepository.summaryBetween(day, day);
        if (!rows.isEmpty()) {
            Object[] r = rows.get(0);
            dto.setBilled(money(r[0]));
            dto.setReceived(money(r[1]));
            dto.setCut(money(r[2]));
            dto.setEntryCount(num(r[3]));
            dto.setOrderedPieces(num(r[4]));
            dto.setReceivedPieces(num(r[5]));
        }

        // only items that were ordered on this day
        Map<Long, long[]> byProduct = new HashMap<>();
        for (Object[] r : ledgerEntryRepository.productPieceTotalsBetween(day, day)) {
            byProduct.put((Long) r[0], new long[]{num(r[1]), num(r[2])});
        }
        for (Product p : products.findAllByOrderByIdAsc()) {
            long[] pc = byProduct.get(p.getId());
            if (pc == null || (pc[0] == 0 && pc[1] == 0)) continue;
            dto.getProducts().add(new DaybookDto.ProductRow(p.getName(), p.getQuantity(), pc[0], pc[1]));
        }

        // only shops that had entries that day
        Map<Long, Shop> shopById = new HashMap<>();
        for (Shop s : shops.findAll()) shopById.put(s.getId(), s);

        for (Object[] r : ledgerEntryRepository.shopTotalsBetween(day, day)) {
            Shop s = shopById.get((Long) r[0]);
            if (s == null) continue;
            dto.getShops().add(new DaybookDto.ShopRow(
                    s.getId(), s.getName(),
                    money(r[1]), money(r[2]), money(r[3]),
                    num(r[4]), num(r[5])));
        }
        dto.getShops().sort(Comparator.comparing(DaybookDto.ShopRow::getName, String.CASE_INSENSITIVE_ORDER));
        return dto;
    }

    // =====================================================================
    //  STOCK HELPERS
    // =====================================================================

    /**
     * Moves stock for a change in DELIVERED pieces and logs ONE history row.
     * delta > 0 : more pieces delivered -> leave stock (SALE)
     * delta < 0 : pieces returned       -> back into stock (SALE_REVERSAL)
     * delta = 0 : nothing is moved, nothing is logged.
     */
    private Product move(Long productId, int delta, String ref) {
        Product p = lock(productId);
        if (delta > 0) {
            take(p, delta);
            stockMovementService.record(p, MovementType.SALE, -delta, ref + " [delivered +" + delta + "]", null);
        } else if (delta < 0) {
            giveBack(p, -delta);
            stockMovementService.record(p, MovementType.SALE_REVERSAL, -delta, ref + " [returned " + (-delta) + "]", null);
        }
        return p;
    }

    private Product lock(Long productId) {
        return products.findByIdForUpdate(productId)
                .orElseThrow(() -> new BusinessException("Inventory item not found"));
    }

    private void take(Product p, int qty) {
        if (p.getQuantity() < qty) {
            throw new BusinessException("Not enough stock for " + p.getName()
                    + ": available " + p.getQuantity() + ", needed " + qty);
        }
        p.setQuantity(p.getQuantity() - qty);
    }

    private void giveBack(Product p, int qty) {
        p.setQuantity(p.getQuantity() + qty);
    }

    // =====================================================================
    //  VALIDATION / COPY / NUMBER HELPERS
    // =====================================================================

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
        if (f.getPiecesReceived() < 0)
            throw new BusinessException("Received pieces cannot be negative");
        if (f.getPiecesReceived() > f.getPieceQuantity())
            throw new BusinessException("Received pieces cannot exceed ordered pieces");
    }

    private void copy(LedgerEntry e, LedgerEntry f, Product product) {
        e.setEntryDate(f.getEntryDate());
        e.setDescription(f.getDescription() == null || f.getDescription().isBlank() ? null : f.getDescription().trim());
        e.setRatePerPiece(f.getRatePerPiece().setScale(2, RoundingMode.HALF_UP));
        e.setPersonalCut(f.getPersonalCut().setScale(2, RoundingMode.HALF_UP));
        e.setPieceQuantity(f.getPieceQuantity());
        e.setPaymentReceived(f.getPaymentReceived().setScale(2, RoundingMode.HALF_UP));
        e.setProduct(product);
        e.setPiecesReceived(product == null ? 0 : f.getPiecesReceived());
    }

    private static long num(Object v) {
        return v == null ? 0 : ((Number) v).longValue();
    }

    private static BigDecimal money(Object v) {
        BigDecimal b = v == null ? BigDecimal.ZERO : new BigDecimal(v.toString());
        return b.setScale(2, RoundingMode.HALF_UP);
    }
}






















//package com.ledger.service;
//
//import com.ledger.dto.DaybookDto;
//import com.ledger.dto.LedgerSummaryDto;
//import com.ledger.entity.LedgerEntry;
//import com.ledger.entity.MovementType;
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
//import java.util.*;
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
//    private final StockMovementService stockMovementService;
//
//    public LedgerService(LedgerEntryRepository ledgerEntryRepository, ShopRepository shops,
//                         ProductRepository products, StockMovementService stockMovementService) {
//        this.ledgerEntryRepository = ledgerEntryRepository;
//        this.shops = shops;
//        this.products = products;
//        this.stockMovementService = stockMovementService;
//    }
//
//    /** ADD: save entry, deduct stock, log the sale. */
//    @Transactional
//    public LedgerEntry add(Long shopId, Long productId, LedgerEntry form, String username) {
//        Shop shop = shops.findById(shopId).orElseThrow(() -> new BusinessException("Shop not found"));
//        check(form, productId);
//
//        int qty = form.getPieceQuantity();
//        Product product = qty > 0 ? deduct(productId, qty) : null;
//
//        LedgerEntry e = new LedgerEntry();
//        e.setShop(shop);
//        e.setCreatedBy(username);
//        copy(e, form, product);
//        LedgerEntry saved = ledgerEntryRepository.save(e);
//
//        if (product != null) {
//            stockMovementService.record(product, MovementType.SALE, -qty,
//                    "Ledger entry #" + saved.getId() + " - " + shop.getName(), null);
//        }
//        return saved;
//    }
//
//    /** UPDATE: return the old pieces, take the new pieces, log both. */
//    @Transactional
//    public LedgerEntry update(Long id, Long productId, LedgerEntry form) {
//        if (id == null) throw new BusinessException("Entry id is required");
//        LedgerEntry e = ledgerEntryRepository.findById(id).orElseThrow(() -> new BusinessException("Entry not found"));
//        check(form, productId);
//
//        String ref = "Ledger entry #" + e.getId() + " - " + e.getShop().getName() + " (edited)";
//
//        if (e.getProduct() != null && e.getPieceQuantity() > 0) {
//            Product back = restore(e.getProduct().getId(), e.getPieceQuantity());
//            stockMovementService.record(back, MovementType.SALE_REVERSAL, e.getPieceQuantity(), ref, null);
//        }
//
//        int qty = form.getPieceQuantity();
//        Product product = qty > 0 ? deduct(productId, qty) : null;
//        if (product != null) {
//            stockMovementService.record(product, MovementType.SALE, -qty, ref, null);
//        }
//
//        copy(e, form, product);
//        return e;
//    }
//
//    /** DELETE: return the pieces, log it, remove the entry. Returns shop id for the redirect. */
//    @Transactional
//    public Long delete(Long id) {
//        LedgerEntry e = ledgerEntryRepository.findById(id).orElseThrow(() -> new BusinessException("Entry not found"));
//        Long shopId = e.getShop().getId();
//
//        if (e.getProduct() != null && e.getPieceQuantity() > 0) {
//            Product back = restore(e.getProduct().getId(), e.getPieceQuantity());
//            stockMovementService.record(back, MovementType.SALE_REVERSAL, e.getPieceQuantity(),
//                    "Ledger entry #" + e.getId() + " - " + e.getShop().getName() + " (deleted)", null);
//        }
//        ledgerEntryRepository.delete(e);
//        return shopId;
//    }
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
//
//
//
//        // per-shop totals inside the period: shopId -> [billed, received, cut]
//        Map<Long, BigDecimal[]> period = new HashMap<>();
//        Map<Long, long[]> pieces = new HashMap<>();   // shopId -> [ordered, received]
//        for (Object[] r : ledgerEntryRepository.shopTotalsBetween(f, t)) {
//            Long id = (Long) r[0];
//            period.put(id, new BigDecimal[]{money(r[1]), money(r[2]), money(r[3])});
//            pieces.put(id, new long[]{r[4] == null ? 0 : ((Number) r[4]).longValue(),
//                    r[5] == null ? 0 : ((Number) r[5]).longValue()});
//        }
////        Map<Long, BigDecimal[]> period = new HashMap<>();
////        for (Object[] r : ledgerEntryRepository.shopTotalsBetween(f, t)) {
////            period.put((Long) r[0], new BigDecimal[]{money(r[1]), money(r[2]), money(r[3])});
////        }
//
//        // per-shop (billed - received) before the From date: shopId -> net
//        Map<Long, BigDecimal> before = new HashMap<>();
//        if (from != null) {
//            for (Object[] r : ledgerEntryRepository.shopNetBefore(from)) {
//                before.put((Long) r[0], money(r[1]));
//            }
//        }
//
//        LedgerSummaryDto dto = new LedgerSummaryDto();
//        dto.setFrom(from);
//        dto.setTo(to);
//        dto.setShopCount(shops.count());
//
//        List<Shop> allShops = new ArrayList<>(shops.findAll());
//        allShops.sort(Comparator.comparing(Shop::getName, String.CASE_INSENSITIVE_ORDER));
//
//        BigDecimal totOpening = BigDecimal.ZERO;
//        for (Shop s : allShops) {
//            BigDecimal pending = money(s.getOpeningPending());
//            BigDecimal opening = pending.add(before.getOrDefault(s.getId(), BigDecimal.ZERO));
//            BigDecimal[] p = period.getOrDefault(s.getId(),
//                    new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO});
//            long[] pc = pieces.getOrDefault(s.getId(), new long[]{0, 0});
//
//            totOpening = totOpening.add(opening);   // every shop counts, even with no entries
//
//            // list a shop if it has entries in the period or carries a balance
//            boolean active = period.containsKey(s.getId()) || opening.signum() != 0;
//            if (active) {
//                dto.getShops().add(new LedgerSummaryDto.ShopRow(
//                        s.getName(), opening, p[0], p[1], p[2], pc[0], pc[1]));
//            }
//        }
//        dto.setOpening(totOpening);
//
//        List<Object[]> rows = ledgerEntryRepository.summaryBetween(f, t);
//        if (!rows.isEmpty()) {
//            Object[] r = rows.get(0);
//            dto.setBilled(money(r[0]));
//            dto.setReceived(money(r[1]));
//            dto.setCut(money(r[2]));
////            dto.setEntryCount(((Number) r[3]).longValue());
//
//            dto.setEntryCount(((Number) r[3]).longValue());
//            long ordered  = ((Number) r[4]).longValue();
//            long receivedPcs = ((Number) r[5]).longValue();
//            dto.setOrderedPieces(ordered);
//            dto.setReceivedPieces(receivedPcs);
//            dto.setPendingPieces(ordered - receivedPcs);
//        }
//        return dto;
//    }
//
//
//
//
//    //================================DAYBOOK===========================================
//
//    /** Daybook: totals of ALL shops for one day. date = null means today. */
//    @Transactional(readOnly = true)
//    public DaybookDto getDaybook(LocalDate date) {
//        LocalDate day = date == null ? LocalDate.now() : date;
//
//        DaybookDto dto = new DaybookDto();
//        dto.setDate(day);
//        dto.setToday(day.equals(LocalDate.now()));
//
//        // overall totals: [billed, received, cut, entryCount, orderedPieces, receivedPieces]
//        List<Object[]> rows = ledgerEntryRepository.summaryBetween(day, day);
//        if (!rows.isEmpty()) {
//            Object[] r = rows.get(0);
//            dto.setBilled(money(r[0]));
//            dto.setReceived(money(r[1]));
//            dto.setCut(money(r[2]));
//            dto.setEntryCount(num(r[3]));
//            dto.setOrderedPieces(num(r[4]));
//            dto.setReceivedPieces(num(r[5]));
//        }
//
//        // every inventory item, with zeros for items that had no entries that day
//        Map<Long, long[]> byProduct = new HashMap<>();
//        for (Object[] r : ledgerEntryRepository.productPieceTotalsBetween(day, day)) {
//            byProduct.put((Long) r[0], new long[]{num(r[1]), num(r[2])});
//        }
////        for (Product p : products.findAllByOrderByIdAsc()) {
////            long[] pc = byProduct.getOrDefault(p.getId(), new long[]{0, 0});
////            dto.getProducts().add(new DaybookDto.ProductRow(p.getName(), p.getQuantity(), pc[0], pc[1]));
////        }
//        for (Product p : products.findAllByOrderByIdAsc()) {
//            long[] pc = byProduct.get(p.getId());
//            if (pc == null || (pc[0] == 0 && pc[1] == 0)) continue;   // not ordered on this day
//            dto.getProducts().add(new DaybookDto.ProductRow(p.getName(), p.getQuantity(), pc[0], pc[1]));
//        }
//
//        // only shops that had entries that day
//        Map<Long, Shop> shopById = new HashMap<>();
//        for (Shop s : shops.findAll()) shopById.put(s.getId(), s);
//
//        for (Object[] r : ledgerEntryRepository.shopTotalsBetween(day, day)) {
//            Shop s = shopById.get((Long) r[0]);
//            if (s == null) continue;
//            dto.getShops().add(new DaybookDto.ShopRow(
//                    s.getId(), s.getName(),
//                    money(r[1]), money(r[2]), money(r[3]),
//                    num(r[4]), num(r[5])));
//        }
//        dto.getShops().sort(Comparator.comparing(DaybookDto.ShopRow::getName, String.CASE_INSENSITIVE_ORDER));
//        return dto;
//    }
//
//
//
//    // ---------------- helpers ----------------
//
//    private static long num(Object v) {
//        return v == null ? 0 : ((Number) v).longValue();
//    }
//
//    private static BigDecimal money(Object v) {
//        BigDecimal b = v == null ? BigDecimal.ZERO : new BigDecimal(v.toString());
//        return b.setScale(2, RoundingMode.HALF_UP);
//    }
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
//    private Product restore(Long productId, int qty) {
//        Product p = products.findByIdForUpdate(productId)
//                .orElseThrow(() -> new BusinessException("Inventory item not found"));
//        p.setQuantity(p.getQuantity() + qty);
//        return p;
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
//        if (f.getPiecesReceived() < 0)
//            throw new BusinessException("Received pieces cannot be negative");
//
//        if (f.getPiecesReceived() > f.getPieceQuantity())
//            throw new BusinessException("Received pieces cannot exceed ordered pieces");
//    }
//
//    private void copy(LedgerEntry e, LedgerEntry f, Product product) {
//        e.setEntryDate(f.getEntryDate());
//        e.setDescription(f.getDescription() == null || f.getDescription().isBlank() ? null : f.getDescription().trim());
//        e.setRatePerPiece(f.getRatePerPiece().setScale(2, RoundingMode.HALF_UP));
//        e.setPersonalCut(f.getPersonalCut().setScale(2, RoundingMode.HALF_UP));
//        e.setPieceQuantity(f.getPieceQuantity());
//        e.setPaymentReceived(f.getPaymentReceived().setScale(2, RoundingMode.HALF_UP));
//        e.setProduct(product);
//        e.setPiecesReceived(f.getPiecesReceived());
//    }
//}
