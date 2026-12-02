package com.ledger.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "shops")
public class Shop {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Shop name is required")
    @Size(max = 150, message = "Max 150 characters")
    @Column(nullable = false, length = 150)
    private String name;

    @NotBlank(message = "Address is required")
    @Size(max = 255, message = "Max 255 characters")
    @Column(nullable = false)
    private String address;

    @Size(max = 30, message = "Max 30 characters")
    private String phone;

    @DecimalMin(value = "0.00", message = "Opening pending cannot be negative")
    @Column(name = "opening_pending", nullable = false, precision = 14, scale = 2)
    private BigDecimal openingPending = BigDecimal.ZERO;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
        if (openingPending == null) openingPending = BigDecimal.ZERO;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public BigDecimal getOpeningPending() { return openingPending; }
    public void setOpeningPending(BigDecimal openingPending) { this.openingPending = openingPending; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}