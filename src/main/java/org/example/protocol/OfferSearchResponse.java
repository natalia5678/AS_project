package org.example.protocol;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.example.model.Accommodation;
import org.example.model.TransportOption;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OfferSearchResponse {
    private String requestId;
    private String providerAgent;
    private List<TransportOption> transportOptions;
    private List<Accommodation> accommodations;
}