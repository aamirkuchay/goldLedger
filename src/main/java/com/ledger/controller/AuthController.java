//package com.ledger.controller;
//
//import com.ledger.service.UserService;
//import com.ledger.soap.Payload.*;
//import org.springframework.http.HttpStatus;
//import org.springframework.http.ResponseEntity;
//import org.springframework.security.core.Authentication;
//import org.springframework.stereotype.Controller;
//import org.springframework.web.bind.annotation.*;
//
//@Controller
//public class AuthController {
//
//    private final UserService userService;
//
//    public AuthController(UserService userService) {
//        this.userService = userService;
//    }
//
//    // ---------- HTML pages ----------
//    @GetMapping({"/", "/login"})
//    public String loginPage()
//    { return "forward:/login.html"; }
//
//    @GetMapping("/signup")
//    public String signupPage() { return "forward:/signup.html"; }
//
//    @GetMapping("/dashboard")
//    public String dashboardPage() { return "forward:/dashboard.html"; }
//
//    // ---------- PUBLIC APIs ----------
//    @PostMapping("/api/auth/signup")
//    @ResponseBody
//    public ResponseEntity<SignupResponse> signup(@RequestBody SignupRequest request) {
//        SignupResponse res = userService.signup(request);
//        return ResponseEntity.status(res.success ? HttpStatus.CREATED : HttpStatus.BAD_REQUEST).body(res);
//    }
//
//    @PostMapping("/api/auth/login")
//    @ResponseBody
//    public ResponseEntity<LoginResponse> login(@RequestBody LoginRequest request) {
//        LoginResponse res = userService.login(request);
//        return ResponseEntity.status(res.success ? HttpStatus.OK : HttpStatus.UNAUTHORIZED).body(res);
//    }
//
//    // ---------- LOGGED-IN USER ----------
//    @GetMapping("/api/user/profile")
//    @ResponseBody
//    public GetProfileResponse profile(Authentication auth) {
//        return userService.profile(auth.getName());
//    }
//
//    // ---------- ADMIN ONLY ----------
//    @GetMapping("/api/admin/users")
//    @ResponseBody
//    public GetAllUsersResponse allUsers() {
//        return userService.allUsers();
//    }
//}