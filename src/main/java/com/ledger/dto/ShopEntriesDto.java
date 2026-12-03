package com.ledger.dto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class ShopEntriesDto {

    private Long shopId;
    private String shopName;
    private String shopAddress;
    private List<LedgerReportDto.Row> entries = new ArrayList<>();
    private int page;
    private int size;
    private int totalPages;
    private long totalElements;
    private boolean first;
    private boolean last;
    private BigDecimal billed   = BigDecimal.ZERO;
    private BigDecimal received = BigDecimal.ZERO;
    private BigDecimal cut      = BigDecimal.ZERO;
    private BigDecimal net      = BigDecimal.ZERO;
    private BigDecimal openingPending = BigDecimal.ZERO;
    private BigDecimal balance        = BigDecimal.ZERO;

    public Long getShopId() { return shopId; }
    public void setShopId(Long shopId) { this.shopId = shopId; }
    public String getShopName() { return shopName; }
    public void setShopName(String shopName) { this.shopName = shopName; }
    public String getShopAddress() { return shopAddress; }
    public void setShopAddress(String shopAddress) { this.shopAddress = shopAddress; }
    public List<LedgerReportDto.Row> getEntries() { return entries; }
    public void setEntries(List<LedgerReportDto.Row> entries) { this.entries = entries; }
    public int getPage() { return page; }
    public void setPage(int page) { this.page = page; }
    public int getSize() { return size; }
    public void setSize(int size) { this.size = size; }
    public int getTotalPages() { return totalPages; }
    public void setTotalPages(int totalPages) { this.totalPages = totalPages; }
    public long getTotalElements() { return totalElements; }
    public void setTotalElements(long totalElements) { this.totalElements = totalElements; }
    public boolean isFirst() { return first; }
    public void setFirst(boolean first) { this.first = first; }
    public boolean isLast() { return last; }
    public void setLast(boolean last) { this.last = last; }
    public BigDecimal getBilled() { return billed; }
    public void setBilled(BigDecimal billed) { this.billed = billed; }
    public BigDecimal getReceived() { return received; }
    public void setReceived(BigDecimal received) { this.received = received; }
    public BigDecimal getCut() { return cut; }
    public void setCut(BigDecimal cut) { this.cut = cut; }
    public BigDecimal getNet() { return net; }
    public void setNet(BigDecimal net) { this.net = net; }
    public BigDecimal getOpeningPending() { return openingPending; }
    public void setOpeningPending(BigDecimal openingPending) { this.openingPending = openingPending; }
    public BigDecimal getBalance() { return balance; }
    public void setBalance(BigDecimal balance) { this.balance = balance; }
}