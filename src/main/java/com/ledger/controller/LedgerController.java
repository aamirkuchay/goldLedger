package com.ledger.controller;

import com.ledger.dto.LedgerSummaryDto;
import com.ledger.entity.LedgerEntry;
import com.ledger.entity.Shop;
import com.ledger.exception.BusinessException;
import com.ledger.repository.LedgerEntryRepository;
import com.ledger.repository.ProductRepository;
import com.ledger.repository.ShopRepository;
import com.ledger.service.LedgerService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

@Controller
@RequestMapping("/ledger")
public class LedgerController {

    @Autowired
    LedgerService ledgerService;
    @Autowired
    LedgerEntryRepository entryRepository;
    @Autowired
    ShopRepository shopRepository;
    @Autowired
    ProductRepository productRepository;

    // ---------- 1. choose a shop (with totals) ----------


    @GetMapping
    public String shops(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size,
            Model model) {

        String term = q == null ? "" : q.trim().toLowerCase();

        // Validate pagination parameters
        page = Math.max(page, 0);
        size = Math.max(1, Math.min(size, 50));

        // Fetch and filter shops
        List<Shop> allShops = new ArrayList<>(shopRepository.findAll());

        if (!term.isEmpty()) {
            allShops.removeIf(s ->
                    s.getName() == null ||
                            !s.getName().toLowerCase().contains(term)
            );
        }

        // Sort shops alphabetically
        allShops.sort(
                Comparator.comparing(
                        Shop::getName,
                        Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)
                )
        );

        // Calculate pagination
        int totalItems = allShops.size();
        int totalPages = (int) Math.ceil((double) totalItems / size);

        // Prevent requesting a page outside the available range
        if (totalPages > 0 && page >= totalPages) {
            page = totalPages - 1;
        }

        int start = page * size;
        int end = Math.min(start + size, totalItems);

        List<Shop> shops = totalItems == 0
                ? new ArrayList<>()
                : new ArrayList<>(allShops.subList(start, end));

        // Initialize financial maps
        Map<Long, BigDecimal> billed = new HashMap<>();
        Map<Long, BigDecimal> received = new HashMap<>();
        Map<Long, BigDecimal> balance = new HashMap<>();
        Map<Long, BigDecimal> cut = new HashMap<>();
        Map<Long, BigDecimal> openingPendingAmount = new HashMap<>();

        for (Shop s : shops) {
            billed.put(s.getId(), BigDecimal.ZERO);
            received.put(s.getId(), BigDecimal.ZERO);
            cut.put(s.getId(), BigDecimal.ZERO);
        }

        // Calculate billed and received amounts
        for (Object[] r : entryRepository.totalsPerShop()) {

            Long shopId = (Long) r[0];

            if (billed.containsKey(shopId)) {
                billed.put(shopId, (BigDecimal) r[1]);
                received.put(shopId, (BigDecimal) r[2]);
            }
        }

        // Calculate personal cuts
        for (Object[] r : entryRepository.totalCutPerShop()) {

            Long shopId = (Long) r[0];

            if (cut.containsKey(shopId)) {
                cut.put(shopId, (BigDecimal) r[1]);
            }
        }
        // Calculate balances (opening pending + billed - received)
        for (Shop s : shops) {
            balance.put(
                    s.getId(),
                    nz(s.getOpeningPending()).add(billed.get(s.getId())).subtract(received.get(s.getId()))
            );
        }

        model.addAttribute("shopList", shops);
        model.addAttribute("billed", billed);
        model.addAttribute("received", received);
        model.addAttribute("balance", balance);
        model.addAttribute("cut", cut);

        model.addAttribute("q", q == null ? "" : q.trim());

        model.addAttribute("currentPage", page);
        model.addAttribute("totalPages", totalPages);
        model.addAttribute("totalItems", totalItems);
        model.addAttribute("pageSize", size);

        return "ledger/ledgerShops";
    }

    // ---------- 2. one shop's ledger ----------

//    @GetMapping("/shop/{shopId}")
//    public String view(@PathVariable Long shopId,
//                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
//                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
//                       Model model, RedirectAttributes redirect) {
//
//        Shop shop = shopRepository.findById(shopId).orElse(null);
//        if (shop == null) {
//            redirect.addFlashAttribute("fail", "Shop not found");
//            return "redirect:/ledger";
//        }
//        if (from != null && to != null && from.isAfter(to)) {
//            model.addAttribute("fail", "'From' date must not be after 'To' date");
//            to = null;
//        }
//
//        // Opening = shop's opening pending + (billed - received) of all entries BEFORE the From date
//        BigDecimal opening = nz(shop.getOpeningPending())
//                .add(from == null ? BigDecimal.ZERO : nz(entryRepository.openingBalance(shopId, from)));
//
//        List<LedgerEntry> list = entryRepository.findLedger(shopId,
//                from == null ? LocalDate.of(1900, 1, 1) : from,
//                to == null ? LocalDate.of(9999, 12, 31) : to);
//
//        List<BigDecimal> running = new ArrayList<>();
//        BigDecimal billed = BigDecimal.ZERO, received = BigDecimal.ZERO,
//                bal = opening, cutTotal = BigDecimal.ZERO;
//        for (LedgerEntry e : list) {
//            billed = billed.add(e.getSubtotal());
//            received = received.add(e.getPaymentReceived());
//            cutTotal = cutTotal.add(e.getCutTotal());          // cut x pieces
//            bal = bal.add(e.getSubtotal()).subtract(e.getPaymentReceived());
//            running.add(bal);
//        }
//
//        model.addAttribute("shop", shop);
//        model.addAttribute("entries", list);
//        model.addAttribute("running", running);
//        model.addAttribute("opening", opening);
//        model.addAttribute("billed", billed);
//        model.addAttribute("received", received);
//        model.addAttribute("balance", bal);                    // = opening + billed - received
//        model.addAttribute("cutTotal", cutTotal);
//        model.addAttribute("from", from);
//        model.addAttribute("to", to);
//        return "ledger/ledgerView";
//    }






    @GetMapping("/shop/{shopId}")
    public String view(@PathVariable Long shopId,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                       @RequestParam(defaultValue = "0") int page,
                       @RequestParam(defaultValue = "15") int size,
                       Model model, RedirectAttributes redirect) {

        Shop shop = shopRepository.findById(shopId).orElse(null);
        if (shop == null) {
            redirect.addFlashAttribute("fail", "Shop not found");
            return "redirect:/ledger";
        }
        if (from != null && to != null && from.isAfter(to)) {
            model.addAttribute("fail", "'From' date must not be after 'To' date");
            to = null;
        }

        page = Math.max(page, 0);
        size = Math.max(1, Math.min(size, 100));

        LocalDate f = from == null ? LocalDate.of(1900, 1, 1) : from;
        LocalDate t = to == null ? LocalDate.of(9999, 12, 31) : to;

        // opening = shop's opening pending + (billed - received) before the From date
        BigDecimal opening = nz(shop.getOpeningPending())
                .add(from == null ? BigDecimal.ZERO : nz(entryRepository.openingBalance(shopId, from)));

        // totals for the WHOLE period (stat cards)
        Object[] tot = entryRepository.periodTotals(shopId, f, t).get(0);
        BigDecimal billed = nz((BigDecimal) tot[0]);
        BigDecimal received = nz((BigDecimal) tot[1]);
        BigDecimal cutTotal = nz((BigDecimal) tot[2]);
        BigDecimal balance = opening.add(billed).subtract(received);

        // NEWEST FIRST: descending by entryDate, then id
        Sort newestFirst = Sort.by("entryDate").descending().and(Sort.by("id").descending());

        Page<LedgerEntry> result = entryRepository.findLedgerPage(shopId, f, t,
                PageRequest.of(page, size, newestFirst));

        // if the page is past the end (e.g. after a delete), go to the last page
        if (page > 0 && page >= result.getTotalPages() && result.getTotalPages() > 0) {
            page = result.getTotalPages() - 1;
            result = entryRepository.findLedgerPage(shopId, f, t,
                    PageRequest.of(page, size, newestFirst));
        }

        List<LedgerEntry> list = result.getContent();

        // ---- running balance, newest-first ----
        // The newest row shows the FINAL balance (opening + billed - received).
        // Walk from newest -> oldest, subtracting each entry's net to step back.
        List<BigDecimal> running = new ArrayList<>();
        BigDecimal bal = balance; // final closing balance for the whole period
        for (LedgerEntry e : list) {
            running.add(bal);
            bal = bal.subtract(e.getSubtotal()).add(e.getPaymentReceived());
        }

        // pageStart = balance at the top of this page (i.e. the closing balance
        // as of the newest entry on this page). Useful if the template wants it.
        BigDecimal pageStart = list.isEmpty() ? balance : running.get(0);

        model.addAttribute("shop", shop);
        model.addAttribute("entries", list);
        model.addAttribute("running", running);
        model.addAttribute("opening", opening);
        model.addAttribute("pageStart", pageStart);
        model.addAttribute("billed", billed);
        model.addAttribute("received", received);
        model.addAttribute("balance", balance);
        model.addAttribute("cutTotal", cutTotal);
        model.addAttribute("from", from);
        model.addAttribute("to", to);

        model.addAttribute("currentPage", page);
        model.addAttribute("totalPages", result.getTotalPages());
        model.addAttribute("totalItems", result.getTotalElements());
        model.addAttribute("pageSize", size);
        return "ledger/ledgerView";
    }

//    @GetMapping("/shop/{shopId}")
//    public String view(@PathVariable Long shopId,
//                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
//                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
//                       @RequestParam(defaultValue = "0") int page,
//                       @RequestParam(defaultValue = "15") int size,
//                       Model model, RedirectAttributes redirect) {
//
//        Shop shop = shopRepository.findById(shopId).orElse(null);
//        if (shop == null) {
//            redirect.addFlashAttribute("fail", "Shop not found");
//            return "redirect:/ledger";
//        }
//        if (from != null && to != null && from.isAfter(to)) {
//            model.addAttribute("fail", "'From' date must not be after 'To' date");
//            to = null;
//        }
//
//        page = Math.max(page, 0);
//        size = Math.max(1, Math.min(size, 100));
//
//        LocalDate f = from == null ? LocalDate.of(1900, 1, 1) : from;
//        LocalDate t = to == null ? LocalDate.of(9999, 12, 31) : to;
//
//        // opening = shop's opening pending + (billed - received) before the From date
//        BigDecimal opening = nz(shop.getOpeningPending())
//                .add(from == null ? BigDecimal.ZERO : nz(entryRepository.openingBalance(shopId, from)));
//
//        // totals for the WHOLE period (stat cards)
//        Object[] tot = entryRepository.periodTotals(shopId, f, t).get(0);
//        BigDecimal billed = nz((BigDecimal) tot[0]);
//        BigDecimal received = nz((BigDecimal) tot[1]);
//        BigDecimal cutTotal = nz((BigDecimal) tot[2]);
//        BigDecimal balance = opening.add(billed).subtract(received);
//
//        // the requested page (oldest first)
//        Page<LedgerEntry> result = entryRepository.findLedgerPage(shopId, f, t,
//                PageRequest.of(page, size, Sort.by("entryDate").ascending().and(Sort.by("id").descending())));
//
//        // if the page is past the end (e.g. after a delete), go to the last page
//        if (page > 0 && page >= result.getTotalPages() && result.getTotalPages() > 0) {
//            page = result.getTotalPages() - 1;
//            result = entryRepository.findLedgerPage(shopId, f, t,
//                    PageRequest.of(page, size, Sort.by("entryDate").ascending().and(Sort.by("id").descending())));
//        }
//
//        // this page starts from: opening + net of all entries on earlier pages
//        BigDecimal pageStart = opening;
//        if (page > 0) {
//            pageStart = opening.add(nz(entryRepository.netOfFirst(shopId, f, t, page * size)));
//        }
//
//        List<LedgerEntry> list = result.getContent();
//        List<BigDecimal> running = new ArrayList<>();
//        BigDecimal bal = pageStart;
//        for (LedgerEntry e : list) {
//            bal = bal.add(e.getSubtotal()).subtract(e.getPaymentReceived());
//            running.add(bal);
//        }
//
//        model.addAttribute("shop", shop);
//        model.addAttribute("entries", list);
//        model.addAttribute("running", running);
//        model.addAttribute("opening", opening);
//        model.addAttribute("pageStart", pageStart);
//        model.addAttribute("billed", billed);
//        model.addAttribute("received", received);
//        model.addAttribute("balance", balance);
//        model.addAttribute("cutTotal", cutTotal);
//        model.addAttribute("from", from);
//        model.addAttribute("to", to);
//
//        model.addAttribute("currentPage", page);
//        model.addAttribute("totalPages", result.getTotalPages());
//        model.addAttribute("totalItems", result.getTotalElements());
//        model.addAttribute("pageSize", size);
//        return "ledger/ledgerView";
//    }

    // ---------- 3. ADD ----------
    @GetMapping("/add")
    public String addForm(@RequestParam Long shopId, Model model, RedirectAttributes redirect) {
        Shop shop = shopRepository.findById(shopId).orElse(null);
        if (shop == null) {
            redirect.addFlashAttribute("fail", "Shop not found");
            return "redirect:/ledger";
        }
        LedgerEntry entry = new LedgerEntry();
        entry.setEntryDate(LocalDate.now());
        model.addAttribute("entry", entry);
        prepareForm(model, shop, null, false);
        return "ledger/ledgerForm";
    }

    @PostMapping("/add")
    public String add(@Valid @ModelAttribute("entry") LedgerEntry entry, BindingResult result,
                      @RequestParam Long shopId, @RequestParam(required = false) Long productId,
                      Model model, RedirectAttributes redirect, Authentication auth) {

        if (!result.hasErrors()) {
            try {
                ledgerService.add(shopId, productId, entry, auth.getName());
                redirect.addFlashAttribute("success", "Entry saved and inventory updated");
                return "redirect:/ledger/shop/" + shopId;
            } catch (BusinessException e) {
                model.addAttribute("fail", e.getMessage());
            }
        } else {
            model.addAttribute("fail", "Enter fields correctly");
        }
        prepareForm(model, shopRepository.findById(shopId).orElseThrow(), productId, false);
        return "ledger/ledgerForm";
    }

    // ---------- 4. UPDATE ----------
    @GetMapping("/edit/{id}")
    public String editForm(@PathVariable Long id, Model model, RedirectAttributes redirect) {
        LedgerEntry e = entryRepository.findDetail(id).orElse(null);
        if (e == null) {
            redirect.addFlashAttribute("fail", "Entry not found");
            return "redirect:/ledger";
        }
        model.addAttribute("entry", e);
        prepareForm(model, e.getShop(), e.getProduct() == null ? null : e.getProduct().getId(), true);
        return "ledger/ledgerForm";
    }

    @PostMapping("/update")
    public String update(@Valid @ModelAttribute("entry") LedgerEntry entry, BindingResult result,
                         @RequestParam Long shopId, @RequestParam(required = false) Long productId,
                         Model model, RedirectAttributes redirect) {

        if (!result.hasErrors()) {
            try {
                ledgerService.update(entry.getId(), productId, entry);
                redirect.addFlashAttribute("success", "Entry updated and inventory adjusted");
                return "redirect:/ledger/shop/" + shopId;
            } catch (BusinessException e) {
                model.addAttribute("fail", e.getMessage());
            }
        } else {
            model.addAttribute("fail", "Please enter all fields correctly");
        }
        prepareForm(model, shopRepository.findById(shopId).orElseThrow(), productId, true);
        return "ledger/ledgerForm";
    }

    // ---------- 5. DELETE (POST, admin only) ----------
    @PostMapping("/delete/{id}")
    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
        try {
            Long shopId = ledgerService.delete(id);
            redirect.addFlashAttribute("success", "Entry deleted and stock returned to inventory");
            return "redirect:/ledger/shop/" + shopId;
        } catch (BusinessException e) {
            redirect.addFlashAttribute("fail", e.getMessage());
            return "redirect:/ledger";
        }
    }


    @GetMapping("/summary")
    public String summary(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                          Model model) {
        LedgerSummaryDto summary;
        try {
            summary = ledgerService.getSummary(from, to);
        } catch (BusinessException e) {
            model.addAttribute("fail", e.getMessage());
            summary = ledgerService.getSummary(null, null);
        }
        model.addAttribute("summary", summary);
        return "summary/summaryView";
    }


    // ---------- helpers ----------
    private void prepareForm(Model model, Shop shop, Long productId, boolean edit) {
        model.addAttribute("shop", shop);
        model.addAttribute("products", productRepository.findAllByOrderByIdAsc());
        model.addAttribute("productId", productId);
        model.addAttribute("edit", edit);
    }

    private static BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }
}