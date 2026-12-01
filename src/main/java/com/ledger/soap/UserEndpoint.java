package com.ledger.soap;

import com.ledger.service.UserService;
import com.ledger.soap.Payload.*;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.ws.server.endpoint.annotation.Endpoint;
import org.springframework.ws.server.endpoint.annotation.PayloadRoot;
import org.springframework.ws.server.endpoint.annotation.RequestPayload;
import org.springframework.ws.server.endpoint.annotation.ResponsePayload;

@Endpoint
public class UserEndpoint {

    private static final String NS = "http://ledger.com/ws/users";
    private final UserService userService;

    public UserEndpoint(UserService userService) {
        this.userService = userService;
    }

    // ---------- PUBLIC ----------
    @PayloadRoot(namespace = NS, localPart = "signupRequest")
    @ResponsePayload
    public SignupResponse signup(@RequestPayload SignupRequest request) {
        return userService.signup(request);
    }

    @PayloadRoot(namespace = NS, localPart = "loginRequest")
    @ResponsePayload
    public LoginResponse login(@RequestPayload LoginRequest request) {
        return userService.login(request);
    }

    // ---------- AUTHENTICATED (any role) ----------
    @PayloadRoot(namespace = NS, localPart = "getProfileRequest")
    @ResponsePayload
    public GetProfileResponse getProfile(@RequestPayload GetProfileRequest request) {
        Authentication auth = currentAuth();
        if (auth == null) {
            GetProfileResponse res = new GetProfileResponse();
            res.message = "Unauthorized: please login";
            return res;
        }
        return userService.profile(auth.getName());
    }

    // ---------- ADMIN ONLY ----------
    @PayloadRoot(namespace = NS, localPart = "getAllUsersRequest")
    @ResponsePayload
    public GetAllUsersResponse getAllUsers(@RequestPayload GetAllUsersRequest request) {
        Authentication auth = currentAuth();
        GetAllUsersResponse res = new GetAllUsersResponse();
        if (auth == null) {
            res.message = "Unauthorized: please login";
            return res;
        }
        boolean admin = auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        if (!admin) {
            res.message = "Forbidden: admin role required";
            return res;
        }
        return userService.allUsers();
    }

    private Authentication currentAuth() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        if (a == null || !a.isAuthenticated() || a instanceof AnonymousAuthenticationToken) return null;
        return a;
    }
}