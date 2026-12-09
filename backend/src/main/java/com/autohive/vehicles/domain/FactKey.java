package com.autohive.vehicles.domain;

/** Items shown in a vehicle's Trust Profile. A missing database row means "unavailable", never "clean". */
public enum FactKey {
    REGISTRATION("Registration"),
    OWNER_COUNT("Previous owners"),
    ACCIDENT_DISCLOSURE("Accident and damage"),
    INSURANCE("Insurance"),
    PUC("Pollution certificate"),
    SERVICE_HISTORY("Service history"),
    SELLER_IDENTITY("Seller identity");

    private final String label;

    FactKey(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
