package org.example.agents;

import com.google.gson.JsonParseException;
import jade.core.AID;
import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.core.behaviours.WakerBehaviour;
import jade.domain.FIPANames;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;
import lombok.extern.java.Log;
import org.example.model.Accommodation;
import org.example.model.TransportOption;
import org.example.model.TravelPlan;
import org.example.model.TravelRequest;
import org.example.protocol.DfServiceHelper;
import org.example.protocol.JsonCodec;
import org.example.protocol.Messages;
import org.example.protocol.OfferSearchQuery;
import org.example.protocol.OfferSearchResponse;
import org.example.protocol.RankRequest;
import org.example.protocol.RankResponse;
import org.example.protocol.TravelOntology;

import java.util.ArrayList;
import java.util.List;

@Log
public class UserAgent extends Agent {

    private List<TravelRequest> requests = List.of();
    private int currentIndex = 0;
    private int pendingSupplierReplies = 0;
    private int feasibleCount = 0;
    private int infeasibleCount = 0;
    private int totalPlansGenerated = 0;

    private final List<TransportOption> collectedTransports = new ArrayList<>();
    private final List<Accommodation> collectedAccommodations = new ArrayList<>();
    private TravelRequest activeRequest;

    @Override
    @SuppressWarnings("unchecked")
    protected void setup() {
        Object[] args = getArguments();
        if (args != null && args.length > 0 && args[0] instanceof List<?> list) {
            requests = (List<TravelRequest>) list;
        }

        addBehaviour(new MessageListener());

        addBehaviour(new WakerBehaviour(this, 500) {
            @Override
            protected void onWake() {
                processNextRequest();
            }
        });

        log.info(getLocalName() + " activated with " + requests.size() + " user requests in batch");
    }

    private void processNextRequest() {
        if (currentIndex >= requests.size()) {
            log.info(String.format(
                    "%s: BATCH SUMMARY | processed=%d | feasible=%d | infeasible=%d | candidatePlans=%d",
                    getLocalName(), requests.size(), feasibleCount, infeasibleCount, totalPlansGenerated
            ));
            shutdownPlatformCleanly();
            return;
        }

        TravelRequest req = requests.get(currentIndex++);
        this.activeRequest = req;
        collectedTransports.clear();
        collectedAccommodations.clear();

        List<AID> transportAgents = DfServiceHelper.findAgents(this, DfServiceHelper.SERVICE_TRANSPORT);
        List<AID> accommodationAgents = DfServiceHelper.findAgents(this, DfServiceHelper.SERVICE_ACCOMMODATION);
        pendingSupplierReplies = transportAgents.size() + accommodationAgents.size();

        log.info(getLocalName() + " [" + req.getRequestId() + "] " + req.getOrigin() + " -> " + req.getDestination()
                + " (" + req.getNights() + " nights, mode=" + req.getPreferredMode()
                + ") | discovered " + transportAgents.size() + " transport & "
                + accommodationAgents.size() + " accommodation agents via DF");

        OfferSearchQuery query = OfferSearchQuery.builder()
                .requestId(req.getRequestId())
                .origin(req.getOrigin())
                .destination(req.getDestination())
                .nights(req.getNights())
                .maxTransportEur(req.getMaxTransportEur())
                .maxTransportDurationMin(req.getMaxTransportDurationMin())
                .preferredMode(req.getPreferredMode())
                .maxHotelPerNightEur(req.getMaxHotelPerNightEur())
                .minHotelRating(req.getMinHotelRating())
                .maxCenterDistanceKm(req.getMaxCenterDistanceKm())
                .build();

        if (!transportAgents.isEmpty()) {
            send(Messages.create(
                    ACLMessage.REQUEST,
                    FIPANames.InteractionProtocol.FIPA_REQUEST,
                    DfServiceHelper.CONV_SEARCH_TRANSPORT + "-" + req.getRequestId(),
                    query,
                    transportAgents.toArray(new AID[0])
            ));
        }

        if (!accommodationAgents.isEmpty()) {
            send(Messages.create(
                    ACLMessage.REQUEST,
                    FIPANames.InteractionProtocol.FIPA_REQUEST,
                    DfServiceHelper.CONV_SEARCH_ACCOMMODATION + "-" + req.getRequestId(),
                    query,
                    accommodationAgents.toArray(new AID[0])
            ));
        }
    }

    private class MessageListener extends CyclicBehaviour {

        private final MessageTemplate template = MessageTemplate.MatchOntology(TravelOntology.NAME);

        @Override
        public void action() {
            ACLMessage msg = myAgent.receive(template);
            if (msg == null) {
                block();
                return;
            }

            String convId = msg.getConversationId() != null ? msg.getConversationId() : "";

            if (convId.startsWith(TravelOntology.CONV_RANK_PLANS)) {
                if (msg.getPerformative() == ACLMessage.INFORM) {
                    try {
                        RankResponse rankResp = JsonCodec.fromJson(msg.getContent(), RankResponse.class);
                        log.info(getLocalName() + " [" + rankResp.getRequestId()
                                + "] received RankResponse with " + rankResp.getRanking().size() + " ranked plans.");
                    } catch (JsonParseException e) {
                        log.warning(getLocalName() + ": failed to parse RankResponse: " + e.getMessage());
                    }
                } else {
                    log.warning(getLocalName() + ": ranking failed: " + msg.getContent());
                }
                processNextRequest();
                return;
            }

            if (activeRequest != null && convId.endsWith("-" + activeRequest.getRequestId())) {
                pendingSupplierReplies--;
                if (msg.getPerformative() == ACLMessage.INFORM) {
                    try {
                        OfferSearchResponse resp = JsonCodec.fromJson(msg.getContent(), OfferSearchResponse.class);
                        if (resp.getTransportOptions() != null) {
                            collectedTransports.addAll(resp.getTransportOptions());
                        }
                        if (resp.getAccommodations() != null) {
                            collectedAccommodations.addAll(resp.getAccommodations());
                        }
                    } catch (JsonParseException e) {
                        log.warning(getLocalName() + ": failed to parse supplier reply: " + e.getMessage());
                    }
                }

                if (pendingSupplierReplies <= 0) {
                    onAllSuppliersReplied();
                }
            }
        }
    }

    private void onAllSuppliersReplied() {
        TravelRequest req = this.activeRequest;
        this.activeRequest = null;

        log.info(getLocalName() + " [" + req.getRequestId() + "] aggregated "
                + collectedTransports.size() + " transports and "
                + collectedAccommodations.size() + " accommodations.");

        if (collectedTransports.isEmpty() || collectedAccommodations.isEmpty()) {
            infeasibleCount++;
            log.info(getLocalName() + " [" + req.getRequestId() + "] no feasible combinations under strict constraints -> skipping to next request.");
            processNextRequest();
            return;
        }

        List<TravelPlan> plans = new ArrayList<>();
        int idx = 1;
        for (TransportOption t : collectedTransports) {
            for (Accommodation a : collectedAccommodations) {
                double accCost = a.getNightlyPriceEur() * req.getNights();
                double totalCost = t.getPriceEur() + accCost;
                double prefScore = ((a.getRating() / 10.0) + (t.getComfortScore() / 5.0)) / 2.0;

                plans.add(TravelPlan.builder()
                        .planId(req.getRequestId() + "-P" + idx++)
                        .requestId(req.getRequestId())
                        .origin(req.getOrigin())
                        .destination(req.getDestination())
                        .nights(req.getNights())
                        .transport(t)
                        .accommodation(a)
                        .transportCostEur(t.getPriceEur())
                        .accommodationCostEur(accCost)
                        .listCost(totalCost)
                        .negotiatedCost(totalCost)
                        .durationMin(t.getDurationMin())
                        .preferenceScore(prefScore)
                        .negotiationEligible(req.isNegotiationEnabled() && a.isNegotiationEnabled())
                        .build());
            }
        }

        feasibleCount++;
        totalPlansGenerated += plans.size();

        RankRequest rankRequest = RankRequest.builder()
                .request(req)
                .plans(plans)
                .build();

        send(Messages.create(
                ACLMessage.REQUEST,
                FIPANames.InteractionProtocol.FIPA_REQUEST,
                TravelOntology.CONV_RANK_PLANS + "-" + req.getRequestId(),
                rankRequest,
                new AID(TravelOntology.AGENT_RECOMMENDATION, AID.ISLOCALNAME)
        ));
        log.info(getLocalName() + " [" + req.getRequestId() + "] sent " + plans.size()
                + " candidate plans to " + TravelOntology.AGENT_RECOMMENDATION);
    }

    private void shutdownPlatformCleanly() {
        new Thread(() -> {
            try {
                Thread.sleep(200);
                getContainerController().getPlatformController().kill();
            } catch (Exception ignored) {
            }
        }, "jade-shutdown").start();
    }
}