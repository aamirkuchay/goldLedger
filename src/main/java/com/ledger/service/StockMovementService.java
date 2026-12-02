package com.ledger.service;

import com.ledger.entity.MovementType;
import com.ledger.entity.Product;
import com.ledger.entity.StockMovement;
import com.ledger.repository.StockMovementRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Service
public class StockMovementService {

    public static final int PAGE_SIZE = 20;

    private final StockMovementRepository repo;

    public StockMovementService(StockMovementRepository repo) {
        this.repo = repo;
    }

    /**
     * Call right AFTER the product quantity was changed.
     * Joins the caller's transaction: stock + history are saved together or not at all.
     */
    @Transactional
    public void record(Product product, MovementType type, int change, String reference, String note) {
        if (change == 0) return;
        StockMovement m = new StockMovement();
        m.setProduct(product);
        m.setType(type);
        m.setQuantityChange(change);
        m.setBalanceAfter(product.getQuantity());
        m.setReference(trim(reference));
        m.setNote(trim(note));
        m.setCreatedBy(currentUser());
        repo.save(m);
    }

    @Transactional(readOnly = true)
    public Page<StockMovement> search(Long productId, LocalDate from, LocalDate to, int page) {
        LocalDateTime fromTime = from == null ? LocalDateTime.of(1900, 1, 1, 0, 0) : from.atStartOfDay();
        LocalDateTime toTime = to == null ? LocalDateTime.of(9999, 1, 1, 0, 0) : to.plusDays(1).atStartOfDay();
        return repo.search(productId, fromTime, toTime, PageRequest.of(Math.max(page, 0), PAGE_SIZE));
    }

    private static String currentUser() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        if (a == null || !a.isAuthenticated() || a instanceof AnonymousAuthenticationToken) return "system";
        return a.getName();
    }

    private static String trim(String s) {
        if (s == null || s.isBlank()) return null;
        s = s.trim();
        return s.length() > 255 ? s.substring(0, 255) : s;
    }
}