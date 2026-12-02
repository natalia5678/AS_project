package org.example.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransportOption {
    private String optionId;
    private TransportMode mode;
    private String provider;
    private String originCity;
    private String originCountry;
    private String destinationCity;
    private String destinationCountry;
    private String departureTime;
    private String arrivalTime;
    private int durationMin;
    private double priceEur;
    private int transfers;
    private double comfortScore;
    private boolean refundable;
}