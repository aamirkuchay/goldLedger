package com.ledger.dto;

import java.util.ArrayList;
import java.util.List;

/** One row of the MAIN report: shop name + address + its ledger rows (subreport). */
public class ShopLedgerExcelDto {

    private String shopName;
    private String shopAddress;
    private List<LedgerReportDto.Row> entries = new ArrayList<>();

    public ShopLedgerExcelDto() {}

    public ShopLedgerExcelDto(String shopName, String shopAddress, List<LedgerReportDto.Row> entries) {
        this.shopName = shopName;
        this.shopAddress = shopAddress;
        this.entries = entries;
    }

    public String getShopName() { return shopName; }
    public void setShopName(String shopName) { this.shopName = shopName; }
    public String getShopAddress() { return shopAddress; }
    public void setShopAddress(String shopAddress) { this.shopAddress = shopAddress; }
    public List<LedgerReportDto.Row> getEntries() { return entries; }
    public void setEntries(List<LedgerReportDto.Row> entries) { this.entries = entries; }
}