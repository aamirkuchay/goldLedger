package com.ledger.controller;

import com.ledger.dto.StockInForm;
import com.ledger.entity.Product;
import com.ledger.entity.StockMovement;
import com.ledger.exception.BusinessException;
import com.ledger.service.ProductService;
import com.ledger.service.StockMovementService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;

@Controller
@RequestMapping("/product")
public class ProductController {

    @Autowired ProductService productService;
    @Autowired StockMovementService movementService;

    // ---------- LIST ----------
    @GetMapping("/view")
    public String view(Model model) {
        model.addAttribute("productList", productService.getAll());
        return "product/productView";
    }

    // ---------- ADD ----------
    @GetMapping("/add")
    public String addForm(Model model) {
        if (!model.containsAttribute("product")) model.addAttribute("product", new Product());
        model.addAttribute("edit", false);
        return "product/productForm";
    }

    @PostMapping("/add")
    public String add(@Valid @ModelAttribute("product") Product product, BindingResult result,
                      Model model, RedirectAttributes redirect) {
        if (!result.hasErrors()) {
            try {
                Product saved = productService.add(product.getName(), product.getQuantity());
                redirect.addFlashAttribute("success", "Product saved. Opening stock of "
                        + saved.getQuantity() + " pcs recorded in history");
                return "redirect:/product/view";
            } catch (BusinessException e) {
                result.rejectValue("name", "business", e.getMessage());
            }
        }
        model.addAttribute("edit", false);
        model.addAttribute("fail", "Enter fields correctly");
        return "product/productForm";
    }

    // ---------- EDIT ----------
    @GetMapping("/edit/{id}")
    public String editForm(@PathVariable Long id, Model model, RedirectAttributes redirect) {
        return productService.find(id).map(p -> {
            model.addAttribute("product", p);
            model.addAttribute("edit", true);
            return "product/productForm";
        }).orElseGet(() -> {
            redirect.addFlashAttribute("fail", "Product not found");
            return "redirect:/product/view";
        });
    }

    @PostMapping("/update")
    public String update(@Valid @ModelAttribute("product") Product product, BindingResult result,
                         Model model, RedirectAttributes redirect) {
        if (!result.hasErrors()) {
            try {
                productService.update(product.getId(), product.getName(), product.getQuantity());
                redirect.addFlashAttribute("success", "Product updated successfully");
                return "redirect:/product/view";
            } catch (BusinessException e) {
                result.rejectValue("name", "business", e.getMessage());
            }
        }
        model.addAttribute("edit", true);
        model.addAttribute("fail", "Please enter all fields correctly");
        return "product/productForm";
    }

    // ---------- DELETE ----------
    @PostMapping("/delete/{id}")
    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
        try {
            productService.delete(id);
            redirect.addFlashAttribute("success", "Product deleted successfully");
        } catch (BusinessException e) {
            redirect.addFlashAttribute("fail", e.getMessage());
        }
        return "redirect:/product/view";
    }

    // ---------- ADD STOCK (restock) ----------
    @GetMapping("/stock/{id}")
    public String stockForm(@PathVariable Long id, Model model, RedirectAttributes redirect) {
        return productService.find(id).map(p -> {
            StockInForm form = new StockInForm();
            form.setProductId(p.getId());
            model.addAttribute("form", form);
            model.addAttribute("product", p);
            return "product/stockForm";
        }).orElseGet(() -> {
            redirect.addFlashAttribute("fail", "Product not found");
            return "redirect:/product/view";
        });
    }

    @PostMapping("/stock")
    public String stockIn(@Valid @ModelAttribute("form") StockInForm form, BindingResult result,
                          Model model, RedirectAttributes redirect) {
        Product product = productService.find(form.getProductId()).orElse(null);
        if (product == null) {
            redirect.addFlashAttribute("fail", "Product not found");
            return "redirect:/product/view";
        }
        if (!result.hasErrors()) {
            try {
                Product p = productService.stockIn(form.getProductId(), form.getQuantity(), form.getNote());
                redirect.addFlashAttribute("success",
                        form.getQuantity() + " pcs added to " + p.getName() + ". Stock is now " + p.getQuantity());
                return "redirect:/product/history?productId=" + p.getId();
            } catch (BusinessException e) {
                model.addAttribute("fail", e.getMessage());
            }
        }
        model.addAttribute("product", product);
        return "product/stockForm";
    }

    // ---------- HISTORY ----------
    @GetMapping("/history")
    public String history(@RequestParam(required = false) Long productId,
                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                          @RequestParam(defaultValue = "0") int page, Model model) {

        if (from != null && to != null && from.isAfter(to)) {
            model.addAttribute("fail", "'From' date must not be after 'To' date");
            from = null;
            to = null;
        }
        Page<StockMovement> result = movementService.search(productId, from, to, page);

        model.addAttribute("movements", result.getContent());
        model.addAttribute("page", result.getNumber());
        model.addAttribute("total", result.getTotalPages());
        model.addAttribute("records", result.getTotalElements());
        model.addAttribute("products", productService.getAll());
        model.addAttribute("productId", productId);
        model.addAttribute("from", from);
        model.addAttribute("to", to);
        return "product/productHistory";
    }
}
























//package com.ledger.controller;
//
//import com.ledger.dto.StockInForm;
//import com.ledger.entity.Product;
//import com.ledger.entity.StockMovement;
//import com.ledger.exception.BusinessException;
//import com.ledger.service.ProductService;
//import com.ledger.service.StockMovementService;
//import jakarta.validation.Valid;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.data.domain.Page;
//import org.springframework.format.annotation.DateTimeFormat;
//import org.springframework.stereotype.Controller;
//import org.springframework.ui.Model;
//import org.springframework.validation.BindingResult;
//import org.springframework.web.bind.annotation.*;
//import org.springframework.web.servlet.mvc.support.RedirectAttributes;
//
//import java.time.LocalDate;
//
//@Controller
//@RequestMapping("/product")
//public class ProductController {
//
//    @Autowired
//    ProductService productService;
//    @Autowired
//    StockMovementService movementService;
//
//    @GetMapping("/view")
//    public String view(Model model) {
//        model.addAttribute("productList", productService.getAll());
//        return "product/productView";
//    }
//
//    @GetMapping("/add")
//    public String addForm(Model model) {
//        if (!model.containsAttribute("product")) model.addAttribute("product", new Product());
//        model.addAttribute("edit", false);
//        return "product/productForm";
//    }
//
//    @PostMapping("/add")
//    public String add(@Valid @ModelAttribute("product") Product product, BindingResult result,
//                      Model model, RedirectAttributes redirect) {
//        if (!result.hasErrors()) {
//            try {
//                productService.add(product.getName(), product.getQuantity());
//                redirect.addFlashAttribute("success", "Product saved successfully");
//                return "redirect:/product/view";
//            } catch (BusinessException e) {
//                result.rejectValue("name", "business", e.getMessage());
//            }
//        }
//        model.addAttribute("edit", false);
//        model.addAttribute("fail", "Enter fields correctly");
//        return "product/productForm";
//    }
//
//    @GetMapping("/edit/{id}")
//    public String editForm(@PathVariable Long id, Model model, RedirectAttributes redirect) {
//        return productService.getAll().stream().filter(p -> p.getId().equals(id)).findFirst()
//                .map(p -> {
//                    model.addAttribute("product", p);
//                    model.addAttribute("edit", true);
//                    return "product/productForm";
//                })
//                .orElseGet(() -> {
//                    redirect.addFlashAttribute("fail", "Product not found");
//                    return "redirect:/product/view";
//                });
//    }
//
//    @PostMapping("/update")
//    public String update(@Valid @ModelAttribute("product") Product product, BindingResult result,
//                         Model model, RedirectAttributes redirect) {
//        if (!result.hasErrors()) {
//            try {
//                productService.update(product.getId(), product.getName(), product.getQuantity());
//                redirect.addFlashAttribute("success", "Product updated successfully");
//                return "redirect:/product/view";
//            } catch (BusinessException e) {
//                result.rejectValue("name", "business", e.getMessage());
//            }
//        }
//        model.addAttribute("edit", true);
//        model.addAttribute("fail", "Please enter all fields correctly");
//        return "product/productForm";
//    }
//
//    @PostMapping("/delete/{id}")
//    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
//        try {
//            productService.delete(id);
//            redirect.addFlashAttribute("success", "Product deleted successfully");
//        } catch (BusinessException e) {
//            redirect.addFlashAttribute("fail", e.getMessage());
//        }
//        return "redirect:/product/view";
//    }
//
//
//
//
//
//    //-==========================================================================
//
//
//
//}