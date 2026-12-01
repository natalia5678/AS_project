package org.example.protocol;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.example.model.TravelPlan;
import org.example.model.TravelRequest;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RankRequest {
    private TravelRequest request;
    private List<TravelPlan> plans;
}
