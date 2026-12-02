package org.example.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TravelPlan {
    private String planId;
    private String requestId;
    private String origin;
    private String destination;
    private int nights;
    private TransportOption transport;
    private Accommodation accommodation;
    private double transportCostEur;
    private double accommodationCostEur;
    private double listCost;
    private double negotiatedCost;
    private int durationMin;
    private double preferenceScore;
    private boolean negotiationEligible;
}