package com.ledger.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "ledger_entries")
public class LedgerEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "shop_id", nullable = false)
    private Shop shop;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id")
    private Product product;

    @NotNull(message = "Date is required")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    @Column(name = "entry_date", nullable = false)
    private LocalDate entryDate;

    @Size(max = 255, message = "Max 255 characters")
    private String description;

    @DecimalMin(value = "0.00", message = "Rate cannot be negative")
    @Column(name = "rate_per_piece", nullable = false, precision = 14, scale = 2)
    private BigDecimal ratePerPiece = BigDecimal.ZERO;

    @DecimalMin(value = "0.00", message = "Cut cannot be negative")
    @Column(name = "personal_cut", nullable = false, precision = 14, scale = 2)
    private BigDecimal personalCut = BigDecimal.ZERO;

    @Min(value = 0, message = "Quantity cannot be negative")
    @Column(name = "piece_quantity", nullable = false)
    private int pieceQuantity;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal subtotal = BigDecimal.ZERO;   // (rate  * pieces

    @Min(value = 0, message = "Received pieces cannot be negative")
    @Column(name = "pieces_received", nullable = false)
    private int piecesReceived = 0;

    @DecimalMin(value = "0.00", message = "Payment cannot be negative")
    @Column(name = "payment_received", nullable = false, precision = 14, scale = 2)
    private BigDecimal paymentReceived = BigDecimal.ZERO;

    @Column(name = "created_by", length = 50)
    private String createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
        calculateSubtotal();
    }

    /** Pending pieces on this entry (ordered - received). Calculated, not stored. */
    public int getPendingPieces() {
        return pieceQuantity - piecesReceived;
    }

    /** Value of pieces not yet delivered (rate x pending pieces). Calculated, not stored. */
    public BigDecimal getPendingValue() {
        BigDecimal rate = ratePerPiece == null ? BigDecimal.ZERO : ratePerPiece;
        return rate.multiply(BigDecimal.valueOf(getPendingPieces())).setScale(2, RoundingMode.HALF_UP);
    }

    @PreUpdate
    void onUpdate() { calculateSubtotal(); }

    private void calculateSubtotal() {

        BigDecimal rate = ratePerPiece == null ? BigDecimal.ZERO : ratePerPiece;
        subtotal = rate.multiply(BigDecimal.valueOf(pieceQuantity)).setScale(2, RoundingMode.HALF_UP);
//        BigDecimal cut  = personalCut  == null ? BigDecimal.ZERO : personalCut;
//        subtotal = rate.add(cut).multiply(BigDecimal.valueOf(pieceQuantity)).setScale(2, RoundingMode.HALF_UP);
    }

    /** Total cut of this entry (cut x pieces). Calculated, not stored. */
    public BigDecimal getCutTotal() {
        BigDecimal cut = personalCut == null ? BigDecimal.ZERO : personalCut;
        return cut.multiply(BigDecimal.valueOf(pieceQuantity)).setScale(2, RoundingMode.HALF_UP);
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Shop getShop() { return shop; }
    public void setShop(Shop shop) { this.shop = shop; }
    public Product getProduct() { return product; }
    public void setProduct(Product product) { this.product = product; }
    public LocalDate getEntryDate() { return entryDate; }
    public void setEntryDate(LocalDate entryDate) { this.entryDate = entryDate; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public BigDecimal getRatePerPiece() { return ratePerPiece; }
    public void setRatePerPiece(BigDecimal ratePerPiece) { this.ratePerPiece = ratePerPiece; }
    public BigDecimal getPersonalCut() { return personalCut; }
    public void setPersonalCut(BigDecimal personalCut) { this.personalCut = personalCut; }
    public int getPieceQuantity() { return pieceQuantity; }
    public void setPieceQuantity(int pieceQuantity) { this.pieceQuantity = pieceQuantity; }
    public BigDecimal getSubtotal() { return subtotal; }
    public BigDecimal getPaymentReceived() { return paymentReceived; }
    public void setPaymentReceived(BigDecimal paymentReceived) { this.paymentReceived = paymentReceived; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    public int getPiecesReceived() {
        return piecesReceived;
    }

    public void setPiecesReceived(int piecesReceived) {
        this.piecesReceived = piecesReceived;
    }
}