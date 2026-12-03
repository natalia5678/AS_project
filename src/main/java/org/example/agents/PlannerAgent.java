package org.example.agents;

import com.google.gson.JsonParseException;
import jade.core.AID;
import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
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

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

@Log
public class PlannerAgent extends Agent {

    private final Deque<ACLMessage> pendingUserMessages = new ArrayDeque<>();
    private ACLMessage activeUserMessage;
    private TravelRequest activeRequest;
    private int pendingSupplierReplies = 0;

    private final List<TransportOption> collectedTransports = new ArrayList<>();
    private final List<Accommodation> collectedAccommodations = new ArrayList<>();

    @Override
    protected void setup() {
        DfServiceHelper.register(this, DfServiceHelper.SERVICE_PLANNER, getLocalName());
        addBehaviour(new PlannerOrchestratorBehaviour());
        log.info(getLocalName() + " is activated");
    }

    @Override
    protected void takeDown() {
        DfServiceHelper.deregister(this);
    }

    private class PlannerOrchestratorBehaviour extends CyclicBehaviour {

        private final MessageTemplate template = MessageTemplate.MatchOntology(DfServiceHelper.NAME);

        @Override
        public void action() {
            ACLMessage msg = myAgent.receive(template);
            if (msg == null) {
                block();
                return;
            }

            String convId = msg.getConversationId() != null ? msg.getConversationId() : "";

            if (msg.getPerformative() == ACLMessage.REQUEST && convId.startsWith(UserAgent.CONV_PLAN_TRIP + "-")) {
                pendingUserMessages.addLast(msg);
                if (activeRequest == null) {
                    startNextPlanningTask();
                }
                return;
            }

            if (activeRequest != null && convId.equals(DfServiceHelper.CONV_RANK_PLANS + "-" + activeRequest.getRequestId())) {
                if (msg.getPerformative() == ACLMessage.INFORM) {
                    try {
                        RankResponse response = JsonCodec.fromJson(msg.getContent(), RankResponse.class);
                        log.info(getLocalName() + " [" + response.getRequestId()
                                + "] received ranking of " + response.getRanking().size()
                                + " plans from " + msg.getSender().getLocalName()
                                + " -> forwarding to " + activeUserMessage.getSender().getLocalName());
                        send(Messages.reply(activeUserMessage, ACLMessage.INFORM, response));
                    } catch (JsonParseException e) {
                        send(Messages.replyWithReason(activeUserMessage, ACLMessage.FAILURE, "unreadable-rank-response"));
                    }
                } else {
                    send(Messages.replyWithReason(activeUserMessage, msg.getPerformative(), msg.getContent()));
                }
                finishCurrentTask();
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

    private void startNextPlanningTask() {
        if (pendingUserMessages.isEmpty()) {
            return;
        }

        ACLMessage userMsg = pendingUserMessages.removeFirst();
        TravelRequest req;
        try {
            req = JsonCodec.fromJson(userMsg.getContent(), TravelRequest.class);
        } catch (JsonParseException e) {
            send(Messages.replyWithReason(userMsg, ACLMessage.NOT_UNDERSTOOD, "invalid-travel-request: " + e.getMessage()));
            startNextPlanningTask();
            return;
        }

        this.activeUserMessage = userMsg;
        this.activeRequest = req;
        collectedTransports.clear();
        collectedAccommodations.clear();

        List<AID> transportAgents = DfServiceHelper.findAgents(this, DfServiceHelper.SERVICE_TRANSPORT);
        List<AID> accommodationAgents = DfServiceHelper.findAgents(this, DfServiceHelper.SERVICE_ACCOMMODATION);
        pendingSupplierReplies = transportAgents.size() + accommodationAgents.size();

        log.info(getLocalName() + " [" + req.getRequestId() + "] discovered "
                + transportAgents.size() + " transport & " + accommodationAgents.size()
                + " accommodation agents via DF");

        if (pendingSupplierReplies == 0) {
            send(Messages.replyWithReason(activeUserMessage, ACLMessage.FAILURE, "no-supplier-agents-in-df"));
            finishCurrentTask();
            return;
        }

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

    private void onAllSuppliersReplied() {
        TravelRequest req = this.activeRequest;

        log.info(getLocalName() + " [" + req.getRequestId() + "] collected "
                + collectedTransports.size() + " transports and "
                + collectedAccommodations.size() + " accommodations.");

        if (collectedTransports.isEmpty() || collectedAccommodations.isEmpty()) {
            send(Messages.replyWithReason(activeUserMessage, ACLMessage.REFUSE, "no-feasible-combinations"));
            finishCurrentTask();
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

        List<AID> recommenders = DfServiceHelper.findAgents(this, DfServiceHelper.SERVICE_RECOMMENDATION);
        if (recommenders.isEmpty()) {
            send(Messages.replyWithReason(activeUserMessage, ACLMessage.FAILURE, "no-recommendation-service-in-df"));
            finishCurrentTask();
            return;
        }

        AID recommender = recommenders.getFirst();
        RankRequest rankRequest = RankRequest.builder()
                .request(req)
                .plans(plans)
                .build();

        send(Messages.create(
                ACLMessage.REQUEST,
                FIPANames.InteractionProtocol.FIPA_REQUEST,
                DfServiceHelper.CONV_RANK_PLANS + "-" + req.getRequestId(),
                rankRequest,
                recommender
        ));
        log.info(getLocalName() + " [" + req.getRequestId() + "] joined " + plans.size()
                + " candidate plans and sent REQUEST to " + recommender.getLocalName());
    }

    private void finishCurrentTask() {
        this.activeUserMessage = null;
        this.activeRequest = null;
        this.pendingSupplierReplies = 0;
        startNextPlanningTask();
    }
}