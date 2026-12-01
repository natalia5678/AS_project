package org.example.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RankingWeights {

    private double price;
    private double duration;
    private double preference;

    public static RankingWeights defaults() {
        return new RankingWeights(0.40, 0.30, 0.30);
    }

    public RankingWeights normalized() {
        double sum = price + duration + preference;
        if (sum <= 0) return defaults();
        return new RankingWeights(price / sum, duration / sum, preference / sum);
    }
}
