package org.example.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RankedPlan {
    private int rankPosition;
    private TravelPlan plan;
    private ScoreBreakdown score;
}
