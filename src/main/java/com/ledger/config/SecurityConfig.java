package com.ledger.config;

import com.ledger.security.CustomUserDetailsService;
import com.ledger.security.JwtAuthFilter;
import com.ledger.security.JwtService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }


    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, JwtService jwtService,
                                           CustomUserDetailsService uds) throws Exception {
        http
                // SOAP + public REST JSON APIs: stateless, no CSRF token
                // Browser pages/forms: CSRF stays on
                .csrf(csrf -> csrf.ignoringRequestMatchers("/ws","/ws/**", "/api/auth/**"))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/login", "/signup", "/css/**", "/js/**", "/favicon.ico",
                                "/error", "/ws", "/ws/**").permitAll()
                        // Public REST auth endpoints — MUST be here
                        .requestMatchers("/api/auth/**").permitAll()
                        .requestMatchers("/user/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/shop/delete/**").hasRole("ADMIN")
                        .anyRequest().authenticated())
                .formLogin(form -> form
                        .loginPage("/login")
                        .defaultSuccessUrl("/dashboard", true)
                        .permitAll())
                .logout(l -> l.logoutSuccessUrl("/login?logout").permitAll())
                .addFilterBefore(new JwtAuthFilter(jwtService, uds),
                        UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
//    @Bean
//    public SecurityFilterChain filterChain(HttpSecurity http, JwtService jwtService,
//                                           CustomUserDetailsService uds) throws Exception {
//        http
//                // SOAP calls come from signup.js without a CSRF token; pages/forms keep CSRF on
//                .csrf(csrf -> csrf.ignoringRequestMatchers("/ws/**"))
//                .authorizeHttpRequests(auth -> auth
//                        .requestMatchers("/login", "/signup", "/css/**", "/js/**", "/favicon.ico",
//                                "/error", "/ws", "/ws/**").permitAll()
//                        .requestMatchers("/user/**").hasRole("ADMIN")
//                        .requestMatchers(HttpMethod.POST, "/shop/delete/**").hasRole("ADMIN")
//                        .anyRequest().authenticated())
//                .formLogin(form -> form
//                        .loginPage("/login")
//                        .defaultSuccessUrl("/dashboard", true)
//                        .permitAll())
//                .logout(l -> l.logoutSuccessUrl("/login?logout").permitAll())
//                .addFilterBefore(new JwtAuthFilter(jwtService, uds),
//                        UsernamePasswordAuthenticationFilter.class);
//        return http.build();
//    }
}