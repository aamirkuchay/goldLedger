package com.ledger.service;

import com.ledger.entity.MovementType;
import com.ledger.entity.Product;
import com.ledger.exception.BusinessException;
import com.ledger.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class ProductService {

    private final ProductRepository repo;
    private final StockMovementService movements;

    public ProductService(ProductRepository repo, StockMovementService movements) {
        this.repo = repo;
        this.movements = movements;
    }

    @Transactional(readOnly = true)
    public List<Product> getAll() {
        return repo.findAllByOrderByIdAsc();
    }

    @Transactional(readOnly = true)
    public Optional<Product> find(Long id) {
        return id == null ? Optional.empty() : repo.findById(id);
    }

    /** NEW PRODUCT: saves it and records the opening stock. */
    @Transactional
    public Product add(String name, Integer quantity) {
        String n = cleanName(name);
        int q = cleanQty(quantity);
        if (repo.existsByNameIgnoreCase(n)) throw new BusinessException("An item with this name already exists");

        Product p = new Product();
        p.setName(n);
        p.setQuantity(q);
        repo.save(p);

        movements.record(p, MovementType.OPENING, q, "Product created", null);
        return p;
    }

    /** EDIT: if the quantity was changed by hand, the difference is logged as an adjustment. */
    @Transactional
    public Product update(Long id, String name, Integer quantity) {
        if (id == null) throw new BusinessException("Product id is required");
        Product p = repo.findByIdForUpdate(id).orElseThrow(() -> new BusinessException("Product not found"));
        String n = cleanName(name);
        int q = cleanQty(quantity);
        if (repo.existsByNameIgnoreCaseAndIdNot(n, id)) throw new BusinessException("An item with this name already exists");

        int old = p.getQuantity();
        p.setName(n);
        p.setQuantity(q);

        if (q != old) {
            movements.record(p, MovementType.ADJUSTMENT, q - old,
                    "Edited on product page (" + old + " to " + q + ")", null);
        }
        return p;
    }

    /** RESTOCK: adds pieces to the current stock and logs it. */
    @Transactional
    public Product stockIn(Long id, Integer quantity, String note) {
        if (id == null) throw new BusinessException("Product id is required");
        if (quantity == null || quantity <= 0) throw new BusinessException("Quantity must be at least 1");
        Product p = repo.findByIdForUpdate(id).orElseThrow(() -> new BusinessException("Product not found"));

        p.setQuantity(p.getQuantity() + quantity);
        movements.record(p, MovementType.STOCK_IN, quantity, "Stock added", note);
        return p;
    }

    @Transactional
    public void delete(Long id) {
        if (id == null) throw new BusinessException("Product id is required");
        Product p = repo.findById(id).orElseThrow(() -> new BusinessException("Product not found"));
        try {
            repo.delete(p);
            repo.flush();
        } catch (Exception e) {
            throw new BusinessException("Cannot delete: this item has stock history or ledger entries");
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
















//package com.ledger.service;
//
//import com.ledger.entity.Product;
//import com.ledger.exception.BusinessException;
//import com.ledger.repository.ProductRepository;
//import org.springframework.stereotype.Service;
//import org.springframework.transaction.annotation.Transactional;
//
//import java.util.List;
//
//@Service
//public class ProductService {
//
//    private final ProductRepository repo;
//
//    public ProductService(ProductRepository repo) {
//        this.repo = repo;
//    }
//
//    @Transactional(readOnly = true)
//    public List<Product> getAll() {
//        return repo.findAllByOrderByIdAsc();
//    }
//
//    @Transactional
//    public Product add(String name, Integer quantity) {
//        String n = cleanName(name);
//        int q = cleanQty(quantity);
//        if (repo.existsByNameIgnoreCase(n)) throw new BusinessException("An item with this name already exists");
//        Product p = new Product();
//        p.setName(n);
//        p.setQuantity(q);
//        return repo.save(p);
//    }
//
//    @Transactional
//    public Product update(Long id, String name, Integer quantity) {
//        if (id == null) throw new BusinessException("Product id is required");
//        Product p = repo.findById(id).orElseThrow(() -> new BusinessException("Product not found"));
//        String n = cleanName(name);
//        int q = cleanQty(quantity);
//        if (repo.existsByNameIgnoreCaseAndIdNot(n, id)) throw new BusinessException("An item with this name already exists");
//        p.setName(n);
//        p.setQuantity(q);
//        return p;
//    }
//
//    @Transactional
//    public void delete(Long id) {
//        if (id == null) throw new BusinessException("Product id is required");
//        Product p = repo.findById(id).orElseThrow(() -> new BusinessException("Product not found"));
//        try {
//            repo.delete(p);
//            repo.flush();                       // surfaces the FK error here, not at commit
//        } catch (Exception e) {
//            throw new BusinessException("Cannot delete: this item is used in ledger entries");
//        }
//    }
//
//    private String cleanName(String name) {
//        if (name == null || name.isBlank()) throw new BusinessException("Item name is required");
//        if (name.trim().length() > 50) throw new BusinessException("Item name is too long (max 50)");
//        return name.trim();
//    }
//
//    private int cleanQty(Integer q) {
//        if (q == null) return 0;
//        if (q < 0) throw new BusinessException("Stock cannot be negative");
//        return q;
//    }
//
//
//}