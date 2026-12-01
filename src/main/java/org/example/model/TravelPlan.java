package org.example.model;

import lombok.Builder;
import lombok.Data;

@Builder
@Data
public class TravelPlan { // TEMPORARY for compilation
    private int nights;
    private double listCost;
}
