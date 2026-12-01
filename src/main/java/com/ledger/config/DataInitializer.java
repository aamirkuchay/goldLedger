package com.ledger.config;

import com.ledger.entity.Role;
import com.ledger.entity.User;
import com.ledger.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class DataInitializer {

    @Bean
    CommandLineRunner createAdmin(UserRepository repo, PasswordEncoder encoder) {
        return args -> {
            if (!repo.existsByUsername("admin")) {
                User admin = new User();
                admin.setFullName("System Admin");
                admin.setUsername("admin");
                admin.setEmail("admin@azhar.com");
                admin.setPassword(encoder.encode("Admin@123"));   // change after first login
                admin.setRole(Role.ADMIN);
                repo.save(admin);
                System.out.println(">>> Default admin created: admin / Admin@123");
            }
        };
    }
}