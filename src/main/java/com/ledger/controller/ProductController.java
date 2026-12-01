package com.ledger.controller;

import com.ledger.entity.Product;
import com.ledger.exception.BusinessException;
import com.ledger.service.ProductService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/product")
public class ProductController {

    @Autowired
    ProductService productService;

    @GetMapping("/view")
    public String view(Model model) {
        model.addAttribute("productList", productService.getAll());
        return "product/productView";
    }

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
                productService.add(product.getName(), product.getQuantity());
                redirect.addFlashAttribute("success", "Product saved successfully");
                return "redirect:/product/view";
            } catch (BusinessException e) {
                result.rejectValue("name", "business", e.getMessage());
            }
        }
        model.addAttribute("edit", false);
        model.addAttribute("fail", "Enter fields correctly");
        return "product/productForm";
    }

    @GetMapping("/edit/{id}")
    public String editForm(@PathVariable Long id, Model model, RedirectAttributes redirect) {
        return productService.getAll().stream().filter(p -> p.getId().equals(id)).findFirst()
                .map(p -> {
                    model.addAttribute("product", p);
                    model.addAttribute("edit", true);
                    return "product/productForm";
                })
                .orElseGet(() -> {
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
}