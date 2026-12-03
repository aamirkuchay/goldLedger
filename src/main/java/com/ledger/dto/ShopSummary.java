package com.ledger.dto;

import java.math.BigDecimal;

public class ShopSummary {
    private Long shopId;
    private String shopName;
    private String shopAddress;
    private BigDecimal openingPending;
    private BigDecimal billed;
    private BigDecimal received;
    private BigDecimal cut;
    private BigDecimal net;       // billed - received (unchanged meaning)
    private BigDecimal balance;   // openingPending + billed - received
    private long entryCount;

    public ShopSummary() {}

    /** Constructor used by the JPQL `new` expression in the repository. */
    public ShopSummary(Long shopId, String shopName, String shopAddress,
                       BigDecimal openingPending,
                       BigDecimal billed, BigDecimal received, BigDecimal cut,
                       Long entryCount) {
        this.shopId = shopId;
        this.shopName = shopName;
        this.shopAddress = shopAddress;
        this.openingPending = openingPending == null ? BigDecimal.ZERO : openingPending;
        this.billed   = billed   == null ? BigDecimal.ZERO : billed;
        this.received = received == null ? BigDecimal.ZERO : received;
        this.cut      = cut      == null ? BigDecimal.ZERO : cut;
        this.net      = this.billed.subtract(this.received);
        this.balance  = this.openingPending.add(this.billed).subtract(this.received);
        this.entryCount = entryCount == null ? 0L : entryCount;
    }

    public Long getShopId() { return shopId; }
    public void setShopId(Long shopId) { this.shopId = shopId; }
    public String getShopName() { return shopName; }
    public void setShopName(String shopName) { this.shopName = shopName; }
    public String getShopAddress() { return shopAddress; }
    public void setShopAddress(String shopAddress) { this.shopAddress = shopAddress; }
    public BigDecimal getOpeningPending() { return openingPending; }
    public void setOpeningPending(BigDecimal openingPending) { this.openingPending = openingPending; }
    public BigDecimal getBilled() { return billed; }
    public void setBilled(BigDecimal billed) { this.billed = billed; }
    public BigDecimal getReceived() { return received; }
    public void setReceived(BigDecimal received) { this.received = received; }
    public BigDecimal getCut() { return cut; }
    public void setCut(BigDecimal cut) { this.cut = cut; }
    public BigDecimal getNet() { return net; }
    public void setNet(BigDecimal net) { this.net = net; }
    public BigDecimal getBalance() { return balance; }
    public void setBalance(BigDecimal balance) { this.balance = balance; }
    public long getEntryCount() { return entryCount; }
    public void setEntryCount(long entryCount) { this.entryCount = entryCount; }
}