package com.ledger.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Everything the Daybook page shows for ONE day (all shops together). */
public class DaybookDto {

    private LocalDate date;
    private boolean today;

    private BigDecimal billed = BigDecimal.ZERO;     // sum of subtotals
    private BigDecimal received = BigDecimal.ZERO;   // sum of payments received
    private BigDecimal cut = BigDecimal.ZERO;        // sum of (personal cut x pieces)
    private long entryCount;
    private long orderedPieces;
    private long receivedPieces;

    private List<ProductRow> products = new ArrayList<>();
    private List<ShopRow> shops = new ArrayList<>();

    /** Day balance = billed - payment received (today's entries only). */
    public BigDecimal getBalance() { return billed.subtract(received); }

    public long getPendingPieces() { return orderedPieces - receivedPieces; }

    /** 0-100, how much of the ordered pieces has been delivered. */
    public int getFulfilmentPercent() {
        return orderedPieces <= 0 ? 0 : (int) Math.min(100, (receivedPieces * 100) / orderedPieces);
    }

    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }
    public boolean isToday() { return today; }
    public void setToday(boolean today) { this.today = today; }
    public BigDecimal getBilled() { return billed; }
    public void setBilled(BigDecimal billed) { this.billed = billed; }
    public BigDecimal getReceived() { return received; }
    public void setReceived(BigDecimal received) { this.received = received; }
    public BigDecimal getCut() { return cut; }
    public void setCut(BigDecimal cut) { this.cut = cut; }
    public long getEntryCount() { return entryCount; }
    public void setEntryCount(long entryCount) { this.entryCount = entryCount; }
    public long getOrderedPieces() { return orderedPieces; }
    public void setOrderedPieces(long orderedPieces) { this.orderedPieces = orderedPieces; }
    public long getReceivedPieces() { return receivedPieces; }
    public void setReceivedPieces(long receivedPieces) { this.receivedPieces = receivedPieces; }
    public List<ProductRow> getProducts() { return products; }
    public List<ShopRow> getShops() { return shops; }

    /** One inventory item: what was ordered / received / is pending in the day's entries. */
    public static class ProductRow {
        private final String name;
        private final int stock;
        private final long ordered, received;

        public ProductRow(String name, int stock, long ordered, long received) {
            this.name = name;
            this.stock = stock;
            this.ordered = ordered;
            this.received = received;
        }
        public String getName() { return name; }
        public int getStock() { return stock; }
        public long getOrdered() { return ordered; }
        public long getReceived() { return received; }
        public long getPending() { return ordered - received; }
    }

    /** One shop that had entries on the day. */
    public static class ShopRow {
        private final Long id;
        private final String name;
        private final BigDecimal billed, received, cut;
        private final long ordered, receivedPieces;

        public ShopRow(Long id, String name, BigDecimal billed, BigDecimal received, BigDecimal cut,
                       long ordered, long receivedPieces) {
            this.id = id;
            this.name = name;
            this.billed = billed;
            this.received = received;
            this.cut = cut;
            this.ordered = ordered;
            this.receivedPieces = receivedPieces;
        }
        public Long getId() { return id; }
        public String getName() { return name; }
        public BigDecimal getBilled() { return billed; }
        public BigDecimal getReceived() { return received; }
        public BigDecimal getCut() { return cut; }
        public BigDecimal getBalance() { return billed.subtract(received); }
        public long getOrdered() { return ordered; }
        public long getReceivedPieces() { return receivedPieces; }
        public long getPending() { return ordered - receivedPieces; }
    }
}