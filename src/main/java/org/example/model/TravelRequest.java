package org.example.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TravelRequest {
    private String requestId;
    private String origin;
    private String destination;
    private double maxTransportEur;
    private double maxHotelPerNightEur;
    private int nights;
    private TransportMode preferredMode;
    private int maxTransportDurationMin;
    private double minHotelRating;
    private double maxCenterDistanceKm;
    private boolean negotiationEnabled;
    @Builder.Default
    private RankingWeights weights = RankingWeights.defaults();

    public double getTotalMaxBudgetEur() {
        return maxTransportEur + (maxHotelPerNightEur * nights);
    }
}