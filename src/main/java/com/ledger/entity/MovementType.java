package com.ledger.entity;

public enum MovementType {
    OPENING("Opening stock"),
    STOCK_IN("Stock added"),
    ADJUSTMENT("Manual adjustment"),
    SALE("Sold (ledger)"),
    SALE_REVERSAL("Returned (ledger)");

    private final String label;
    MovementType(String label) { this.label = label; }
    public String getLabel() { return label; }
}