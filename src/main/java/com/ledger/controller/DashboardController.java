package com.ledger.controller;

import com.ledger.repository.LedgerEntryRepository;
import com.ledger.repository.ProductRepository;
import com.ledger.repository.ShopRepository;
import com.ledger.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class DashboardController {

    @Autowired ShopRepository shopRepository;
    @Autowired UserRepository userRepository;
    @Autowired
    ProductRepository productRepository;
    @Autowired
    LedgerEntryRepository entryRepository;

    @GetMapping("/dashboard")
    public String dashboard(Authentication auth, Model model) {
        boolean admin = auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        model.addAttribute("username", auth.getName());
        model.addAttribute("admin", admin);
        model.addAttribute("shopCount", shopRepository.count());
        model.addAttribute("userCount", admin ? userRepository.count() : null);
        model.addAttribute("productCount", productRepository.count());
        model.addAttribute("entryCount", entryRepository.count());

        return "dashboard";
    }
}