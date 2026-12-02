package org.example.protocol;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.example.model.TransportMode;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OfferSearchQuery {
    private String requestId;
    private String origin;
    private String destination;
    private int nights;
    private double maxTransportEur;
    private int maxTransportDurationMin;
    private TransportMode preferredMode;
    private double maxHotelPerNightEur;
    private double minHotelRating;
    private double maxCenterDistanceKm;
}