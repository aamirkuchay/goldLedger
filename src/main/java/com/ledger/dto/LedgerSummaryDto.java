package com.ledger.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class LedgerSummaryDto {

    private BigDecimal opening = BigDecimal.ZERO;
    private BigDecimal billed = BigDecimal.ZERO;
    private BigDecimal received = BigDecimal.ZERO;
    private BigDecimal cut = BigDecimal.ZERO;
    private long shopCount;
    private long entryCount;
    private LocalDate from;
    private LocalDate to;
    private long orderedPieces;
    private long receivedPieces;
    private long pendingPieces;
    private List<ShopRow> shops = new ArrayList<>();

    /** opening + billed - received */
    public BigDecimal getBalance() { return opening.add(billed).subtract(received); }

    public BigDecimal getOpening() { return opening; }
    public void setOpening(BigDecimal opening) { this.opening = opening; }
    public BigDecimal getBilled() { return billed; }
    public void setBilled(BigDecimal billed) { this.billed = billed; }
    public BigDecimal getReceived() { return received; }
    public void setReceived(BigDecimal received) { this.received = received; }
    public BigDecimal getCut() { return cut; }
    public void setCut(BigDecimal cut) { this.cut = cut; }
    public long getShopCount() { return shopCount; }
    public void setShopCount(long shopCount) { this.shopCount = shopCount; }
    public long getEntryCount() { return entryCount; }
    public void setEntryCount(long entryCount) { this.entryCount = entryCount; }
    public LocalDate getFrom() { return from; }
    public void setFrom(LocalDate from) { this.from = from; }
    public LocalDate getTo() { return to; }
    public void setTo(LocalDate to) { this.to = to; }
    public List<ShopRow> getShops() { return shops; }
    public void setShops(List<ShopRow> shops) { this.shops = shops; }
    // getters/setters
    public long getOrderedPieces() { return orderedPieces; }
    public void setOrderedPieces(long orderedPieces) { this.orderedPieces = orderedPieces; }
    public long getReceivedPieces() { return receivedPieces; }
    public void setReceivedPieces(long receivedPieces) { this.receivedPieces = receivedPieces; }
    public long getPendingPieces() { return pendingPieces; }
    public void setPendingPieces(long pendingPieces) { this.pendingPieces = pendingPieces; }

    /** One shop inside the selected dates. */
    public static class ShopRow {
        private final String name;
        private final BigDecimal opening, billed, received, cut;
        private final long orderedPieces, receivedPieces;

        public ShopRow(String name, BigDecimal opening, BigDecimal billed, BigDecimal received,
                       BigDecimal cut, long orderedPieces, long receivedPieces) {
            this.name = name;
            this.opening = opening;
            this.billed = billed;
            this.received = received;
            this.cut = cut;
            this.orderedPieces = orderedPieces;
            this.receivedPieces = receivedPieces;
        }
        public String getName() { return name; }
        public BigDecimal getOpening() { return opening; }
        public BigDecimal getBilled() { return billed; }
        public BigDecimal getReceived() { return received; }
        public BigDecimal getCut() { return cut; }
        public BigDecimal getBalance() { return opening.add(billed).subtract(received); }
        public long getOrderedPieces() { return orderedPieces; }
        public long getReceivedPieces() { return receivedPieces; }
        public long getPendingPieces() { return orderedPieces - receivedPieces; }
    }
}
