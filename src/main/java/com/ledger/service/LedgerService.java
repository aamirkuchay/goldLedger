package com.ledger.service;

import com.ledger.entity.LedgerEntry;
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

@Service
public class LedgerService {

    private final LedgerEntryRepository entries;
    private final ShopRepository shops;
    private final ProductRepository products;

    public LedgerService(LedgerEntryRepository entries, ShopRepository shops, ProductRepository products) {
        this.entries = entries;
        this.shops = shops;
        this.products = products;
    }

    /** ADD: save entry + deduct stock. */
    @Transactional
    public LedgerEntry add(Long shopId, Long productId, LedgerEntry form, String username) {
        Shop shop = shops.findById(shopId).orElseThrow(() -> new BusinessException("Shop not found"));
        check(form, productId);

        Product product = form.getPieceQuantity() > 0 ? deduct(productId, form.getPieceQuantity()) : null;

        LedgerEntry e = new LedgerEntry();
        e.setShop(shop);
        e.setCreatedBy(username);
        copy(e, form, product);
        return entries.save(e);
    }

    /** UPDATE: give old pieces back, then take the new pieces. */
    @Transactional
    public LedgerEntry update(Long id, Long productId, LedgerEntry form) {
        if (id == null) throw new BusinessException("Entry id is required");
        LedgerEntry e = entries.findById(id).orElseThrow(() -> new BusinessException("Entry not found"));
        check(form, productId);

        if (e.getProduct() != null && e.getPieceQuantity() > 0) {
            restore(e.getProduct().getId(), e.getPieceQuantity());
        }
        Product product = form.getPieceQuantity() > 0 ? deduct(productId, form.getPieceQuantity()) : null;

        copy(e, form, product);
        return e;
    }

    /** DELETE: give pieces back, remove entry. Returns the shop id for the redirect. */
    @Transactional
    public Long delete(Long id) {
        LedgerEntry e = entries.findById(id).orElseThrow(() -> new BusinessException("Entry not found"));
        Long shopId = e.getShop().getId();
        if (e.getProduct() != null && e.getPieceQuantity() > 0) {
            restore(e.getProduct().getId(), e.getPieceQuantity());
        }
        entries.delete(e);
        return shopId;
    }

    // ---------------- helpers ----------------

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

    private void restore(Long productId, int qty) {
        Product p = products.findByIdForUpdate(productId)
                .orElseThrow(() -> new BusinessException("Inventory item not found"));
        p.setQuantity(p.getQuantity() + qty);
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