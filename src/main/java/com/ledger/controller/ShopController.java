package com.ledger.controller;

import com.ledger.entity.Shop;
import com.ledger.repository.LedgerEntryRepository;
import com.ledger.repository.ShopRepository;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

@Controller
@RequestMapping("/shop")
public class ShopController {

    public static final int ROWS = 15;

    @Autowired
    ShopRepository shopRepository;
    @Autowired
    LedgerEntryRepository ledgerEntryRepository;

    // ---------- ADD ----------
    @GetMapping("/add")
    public String addForm(Model model) {
        if (!model.containsAttribute("shop")) {
            model.addAttribute("shop", new Shop());
        }
        model.addAttribute("edit", false);
        return "shop/shopForm";
    }

    @PostMapping("/add")
    public String add(@Valid @ModelAttribute("shop") Shop shop, BindingResult result,
                      Model model, RedirectAttributes redirect) {

        trim(shop);
        if (!result.hasErrors() && shopRepository.existsByNameIgnoreCase(shop.getName())) {
            result.rejectValue("name", "duplicate", "A shop with this name already exists");
        }
        if (result.hasErrors()) {
            model.addAttribute("edit", false);
            model.addAttribute("fail", "Enter fields correctly");
            return "shop/shopForm";                 // stay on page, errors are shown
        }

        shopRepository.save(shop);
        redirect.addFlashAttribute("success", "Shop saved successfully");
        return "redirect:/shop/view";
    }

    // ---------- VIEW (paged) ----------
    @GetMapping("/view")
    public String view(Model model) {
        return viewPage(0, model);
    }

    @GetMapping("/view/page/{page}")
    public String viewPage(@PathVariable int page, Model model) {
        if (page < 0) page = 0;
        Page<Shop> list = shopRepository.findAll(PageRequest.of(page, ROWS, Sort.by("name").ascending()));
        model.addAttribute("shopList", list.getContent());
        model.addAttribute("page", page);
        model.addAttribute("total", list.getTotalPages());
        model.addAttribute("records", list.getTotalElements());
        model.addAttribute("pageSize", ROWS);
        Map<Long, BigDecimal> cut = new HashMap<>();
        for (Shop s : list) cut.put(s.getId(), BigDecimal.ZERO);
        for (Object[] r : ledgerEntryRepository.totalCutPerShop()) cut.put((Long) r[0], (BigDecimal) r[1]);
        model.addAttribute("cut", cut);
        return "shop/shopView";
    }

    // ---------- EDIT / UPDATE ----------
    @GetMapping("/edit/{id}")
    public String editForm(@PathVariable Long id, Model model, RedirectAttributes redirect) {
        Shop shop = shopRepository.findById(id).orElse(null);
        if (shop == null) {
            redirect.addFlashAttribute("fail", "Shop not found");
            return "redirect:/shop/view";
        }
        model.addAttribute("shop", shop);
        model.addAttribute("edit", true);
        return "shop/shopForm";
    }

    @PostMapping("/update")
    public String update(@Valid @ModelAttribute("shop") Shop shop, BindingResult result,
                         Model model, RedirectAttributes redirect) {

        trim(shop);
        if (!result.hasErrors() && shopRepository.existsByNameIgnoreCaseAndIdNot(shop.getName(), shop.getId())) {
            result.rejectValue("name", "duplicate", "A shop with this name already exists");
        }
        if (result.hasErrors()) {
            model.addAttribute("edit", true);
            model.addAttribute("fail", "Please enter all fields correctly");
            return "shop/shopForm";
        }

        Shop existing = shopRepository.findById(shop.getId()).orElse(null);
        if (existing == null) {
            redirect.addFlashAttribute("fail", "Shop not found");
            return "redirect:/shop/view";
        }
        existing.setName(shop.getName());          // copy fields so createdAt is kept
        existing.setAddress(shop.getAddress());
        existing.setPhone(shop.getPhone());
        existing.setOpeningPending(shop.getOpeningPending());
        shopRepository.save(existing);

        redirect.addFlashAttribute("success", "Shop updated successfully");
        return "redirect:/shop/view";
    }

    // ---------- DELETE (POST, admin only; see SecurityConfig) ----------
    @PostMapping("/delete/{id}")
    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
        try {
            if (!shopRepository.existsById(id)) {
                redirect.addFlashAttribute("fail", "Shop not found");
            } else {
                shopRepository.deleteById(id);
                redirect.addFlashAttribute("success", "Shop deleted successfully");
            }
        } catch (Exception e) {
            redirect.addFlashAttribute("fail", "Shop cannot be deleted");
        }
        return "redirect:/shop/view";
    }

    private void trim(Shop s) {
        if (s.getName() != null) s.setName(s.getName().trim());
        if (s.getAddress() != null) s.setAddress(s.getAddress().trim());
        s.setPhone(s.getPhone() == null || s.getPhone().isBlank() ? null : s.getPhone().trim());
    }
}