package org.example.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PreferenceWeights {

    private double modeMatch;
    private double comfort;
    private double transfers;
    private double hotelRating;
    private double closenessToCentre;
    private double breakfast;
    private double freeCancellation;
    private double refundableTicket;

    public static PreferenceWeights defaults() {
        return new PreferenceWeights(0.20, 0.10, 0.10, 0.20, 0.15, 0.05, 0.10, 0.10);
    }

    public double sum() {
        return modeMatch + comfort + transfers + hotelRating + closenessToCentre + breakfast + freeCancellation + refundableTicket;
    }
}
