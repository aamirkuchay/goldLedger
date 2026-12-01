package com.ledger.soap;

import jakarta.xml.bind.annotation.*;
import java.util.ArrayList;
import java.util.List;

public class Payload {

    @XmlRootElement(name = "signupRequest")
    @XmlAccessorType(XmlAccessType.FIELD)
    public static class SignupRequest {
        public String fullName, username, email, password;
    }

    @XmlRootElement(name = "signupResponse")
    @XmlAccessorType(XmlAccessType.FIELD)
    public static class SignupResponse {
        public boolean success;
        public String message;
    }

    @XmlRootElement(name = "loginRequest")
    @XmlAccessorType(XmlAccessType.FIELD)
    public static class LoginRequest {
        public String username, password;
    }

    @XmlRootElement(name = "loginResponse")
    @XmlAccessorType(XmlAccessType.FIELD)
    public static class LoginResponse {
        public boolean success;
        public String message;
        public String token, username, fullName, role;
    }

    @XmlRootElement(name = "getProfileRequest")
    @XmlAccessorType(XmlAccessType.FIELD)
    public static class GetProfileRequest { }

    @XmlRootElement(name = "getProfileResponse")
    @XmlAccessorType(XmlAccessType.FIELD)
    public static class GetProfileResponse {
        public boolean success;
        public String message;
        public UserInfo user;
    }

    @XmlRootElement(name = "getAllUsersRequest")
    @XmlAccessorType(XmlAccessType.FIELD)
    public static class GetAllUsersRequest { }

    @XmlRootElement(name = "getAllUsersResponse")
    @XmlAccessorType(XmlAccessType.FIELD)
    public static class GetAllUsersResponse {
        public boolean success;
        public String message;
        @XmlElement(name = "user")
        public List<UserInfo> user = new ArrayList<>();
    }

    @XmlType(name = "userInfo")
    @XmlAccessorType(XmlAccessType.FIELD)
    public static class UserInfo {
        public long id;
        public String fullName, username, email, role, createdAt;
    }
}