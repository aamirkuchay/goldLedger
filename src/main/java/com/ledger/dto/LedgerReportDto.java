package com.ledger.dto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class LedgerReportDto {

    private Filter filter;
    private List<ShopSummary> shops = new ArrayList<>();
    private Totals totals;

    public Filter getFilter() { return filter; }
    public void setFilter(Filter filter) { this.filter = filter; }

    public List<ShopSummary> getShops() { return shops; }
    public void setShops(List<ShopSummary> shops) { this.shops = shops; }

    public Totals getTotals() { return totals; }
    public void setTotals(Totals totals) { this.totals = totals; }


    public static class Filter {
        private final String shop, from, to;
        public Filter(String shop, String from, String to) {
            this.shop = shop; this.from = from; this.to = to;
        }
        public String getShop() { return shop; }
        public String getFrom() { return from; }
        public String getTo() { return to; }
    }


    public static class Totals {
        private final BigDecimal billed, received, cut, personalCut, net;
        private final BigDecimal openingPending, closingBalance;
        private final long shopCount, entryCount;

        public Totals(BigDecimal billed, BigDecimal received, BigDecimal cut,
                      BigDecimal openingPending,
                      long shopCount, long entryCount) {
            this.billed          = billed;
            this.received        = received;
            this.cut             = cut;
            this.personalCut     = cut;
            this.net             = billed.subtract(received);
            this.openingPending  = openingPending == null ? BigDecimal.ZERO : openingPending;
            this.closingBalance  = this.openingPending.add(this.net);
            this.shopCount       = shopCount;
            this.entryCount      = entryCount;
        }

        public BigDecimal getBilled() { return billed; }
        public BigDecimal getReceived() { return received; }
        public BigDecimal getCut() { return cut; }
        public BigDecimal getPersonalCut() { return personalCut; }
        public BigDecimal getNet() { return net; }
        public BigDecimal getOpeningPending() { return openingPending; }
        public BigDecimal getClosingBalance() { return closingBalance; }
        public long getShopCount() { return shopCount; }
        public long getEntryCount() { return entryCount; }
    }

//    public static class Totals {
//        private final BigDecimal billed, received, cut, personalCut, net;
//        private final long shopCount, entryCount;
//        public Totals(BigDecimal billed, BigDecimal received, BigDecimal cut,
//                      long shopCount, long entryCount) {
//            this.billed = billed;
//            this.received = received;
//            this.cut = cut;
//            this.personalCut = cut;
//            this.net = billed.subtract(received);
//            this.shopCount = shopCount;
//            this.entryCount = entryCount;
//        }
//        public BigDecimal getBilled() { return billed; }
//        public BigDecimal getReceived() { return received; }
//        public BigDecimal getCut() { return cut; }
//        public BigDecimal getPersonalCut() { return personalCut; }
//        public BigDecimal getNet() { return net; }
//        public long getShopCount() { return shopCount; }
//        public long getEntryCount() { return entryCount; }
//    }


    public static class Row {
        private final Long id, shopId, productId;
        private final String shopName, shopAddress, entryDate, description, item, createdBy;
        private final Integer pieces;
        private final BigDecimal ratePerPiece, personalCutTotal, cutTotal, subtotal, paymentReceived;

        public Row(Long id,
                   Long shopId, String shopName, String shopAddress,
                   String entryDate, String description,
                   Long productId, String item,
                   Integer pieces, BigDecimal ratePerPiece,
                   BigDecimal personalCutTotal, BigDecimal cutTotal,
                   BigDecimal subtotal, BigDecimal paymentReceived,
                   String createdBy) {
            this.id = id;
            this.shopId = shopId;
            this.shopName = shopName;
            this.shopAddress = shopAddress;
            this.entryDate = entryDate;
            this.description = description;
            this.productId = productId;
            this.item = item;
            this.pieces = pieces;
            this.ratePerPiece = ratePerPiece;
            this.personalCutTotal = personalCutTotal;
            this.cutTotal = cutTotal;
            this.subtotal = subtotal;
            this.paymentReceived = paymentReceived;
            this.createdBy = createdBy;
        }

        public Long getId() { return id; }
        public Long getShopId() { return shopId; }
        public String getShopName() { return shopName; }
        public String getShopAddress() { return shopAddress; }
        public String getEntryDate() { return entryDate; }
        public String getDescription() { return description; }
        public Long getProductId() { return productId; }
        public String getItem() { return item; }
        public Integer getPieces() { return pieces; }
        public BigDecimal getRatePerPiece() { return ratePerPiece; }
        public BigDecimal getPersonalCutTotal() { return personalCutTotal; }
        public BigDecimal getCutTotal() { return cutTotal; }
        public BigDecimal getSubtotal() { return subtotal; }
        public BigDecimal getPaymentReceived() { return paymentReceived; }
        public String getCreatedBy() { return createdBy; }
    }
}