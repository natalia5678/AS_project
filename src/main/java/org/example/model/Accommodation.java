package org.example.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Accommodation {
    private String propertyId;
    private String propertyName;
    private String city;
    private String country;
    private String type;
    private int stars;
    private double rating;
    private double distanceCenterKm;
    private double nightlyPriceEur;
    private boolean breakfastIncluded;
    private boolean freeCancellation;
    private boolean wifi;
    private int capacity;
    private boolean negotiationEnabled;
    private int maxDiscountPercent;

    public double getMinNightlyPriceEur() {
        if (!negotiationEnabled || maxDiscountPercent <= 0) {
            return nightlyPriceEur;
        }
        return nightlyPriceEur * (1.0 - (maxDiscountPercent / 100.0));
    }
}