package com.ledger.controller;

import com.ledger.entity.User;
import com.ledger.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/user")
public class UserController {

    public static final int ROWS = 10;

    @Autowired
    UserRepository userRepository;

    @GetMapping("/view")
    public String view(Model model) {
        return viewPage(0, model);
    }

    @GetMapping("/view/page/{page}")
    public String viewPage(@PathVariable int page, Model model) {
        if (page < 0) page = 0;
        Page<User> list = userRepository.findAll(PageRequest.of(page, ROWS, Sort.by("id").ascending()));
        model.addAttribute("userList", list.getContent());
        model.addAttribute("page", page);
        model.addAttribute("total", list.getTotalPages());
        model.addAttribute("records", list.getTotalElements());
        return "user/userView";
    }
}