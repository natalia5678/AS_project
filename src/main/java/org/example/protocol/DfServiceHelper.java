package org.example.protocol;

import jade.core.AID;
import jade.core.Agent;
import jade.domain.DFService;
import jade.domain.FIPAAgentManagement.DFAgentDescription;
import jade.domain.FIPAAgentManagement.ServiceDescription;
import jade.domain.FIPAException;
import lombok.experimental.UtilityClass;
import lombok.extern.java.Log;

import java.util.Arrays;
import java.util.List;

@Log
@UtilityClass
public class DfServiceHelper {

    public static final String SERVICE_TRANSPORT = "transport-service";
    public static final String SERVICE_ACCOMMODATION = "accommodation-service";
    public static final String SERVICE_PLANNER = "planner-service";
    public static final String SERVICE_RECOMMENDATION = "recommendation-service";

    public static final String CONV_SEARCH_TRANSPORT = "search-transport";
    public static final String CONV_SEARCH_ACCOMMODATION = "search-accommodation";

    public void register(Agent agent, String serviceType, String serviceName) {
        DFAgentDescription dfd = new DFAgentDescription();
        dfd.setName(agent.getAID());

        ServiceDescription sd = new ServiceDescription();
        sd.setType(serviceType);
        sd.setName(serviceName);
        dfd.addServices(sd);

        try {
            DFService.register(agent, dfd);
            log.info(agent.getLocalName() + " registered in DF as [" + serviceType + "]");
        } catch (FIPAException e) {
            log.severe(agent.getLocalName() + " failed to register in DF: " + e.getMessage());
        }
    }

    public void deregister(Agent agent) {
        try {
            DFService.deregister(agent);
        } catch (FIPAException ignored) {
        }
    }

    public List<AID> findAgents(Agent agent, String serviceType) {
        DFAgentDescription template = new DFAgentDescription();
        ServiceDescription sd = new ServiceDescription();
        sd.setType(serviceType);
        template.addServices(sd);

        try {
            DFAgentDescription[] results = DFService.search(agent, template);
            return Arrays.stream(results)
                    .map(DFAgentDescription::getName)
                    .toList();
        } catch (FIPAException e) {
            log.warning(agent.getLocalName() + " DF search failed for [" + serviceType + "]: " + e.getMessage());
            return List.of();
        }
    }
}