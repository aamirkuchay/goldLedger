package com.ledger.service;

import com.ledger.entity.Product;
import com.ledger.exception.BusinessException;
import com.ledger.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ProductService {

    private final ProductRepository repo;

    public ProductService(ProductRepository repo) {
        this.repo = repo;
    }

    @Transactional(readOnly = true)
    public List<Product> getAll() {
        return repo.findAllByOrderByIdAsc();
    }

    @Transactional
    public Product add(String name, Integer quantity) {
        String n = cleanName(name);
        int q = cleanQty(quantity);
        if (repo.existsByNameIgnoreCase(n)) throw new BusinessException("An item with this name already exists");
        Product p = new Product();
        p.setName(n);
        p.setQuantity(q);
        return repo.save(p);
    }

    @Transactional
    public Product update(Long id, String name, Integer quantity) {
        if (id == null) throw new BusinessException("Product id is required");
        Product p = repo.findById(id).orElseThrow(() -> new BusinessException("Product not found"));
        String n = cleanName(name);
        int q = cleanQty(quantity);
        if (repo.existsByNameIgnoreCaseAndIdNot(n, id)) throw new BusinessException("An item with this name already exists");
        p.setName(n);
        p.setQuantity(q);
        return p;
    }

    @Transactional
    public void delete(Long id) {
        if (id == null) throw new BusinessException("Product id is required");
        Product p = repo.findById(id).orElseThrow(() -> new BusinessException("Product not found"));
        try {
            repo.delete(p);
            repo.flush();                       // surfaces the FK error here, not at commit
        } catch (Exception e) {
            throw new BusinessException("Cannot delete: this item is used in ledger entries");
        }
    }

    private String cleanName(String name) {
        if (name == null || name.isBlank()) throw new BusinessException("Item name is required");
        if (name.trim().length() > 50) throw new BusinessException("Item name is too long (max 50)");
        return name.trim();
    }

    private int cleanQty(Integer q) {
        if (q == null) return 0;
        if (q < 0) throw new BusinessException("Stock cannot be negative");
        return q;
    }
}