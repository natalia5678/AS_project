package org.example.agents;

import com.google.gson.JsonParseException;
import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;
import lombok.extern.java.Log;
import org.example.model.Accommodation;
import org.example.protocol.DfServiceHelper;
import org.example.protocol.JsonCodec;
import org.example.protocol.Messages;
import org.example.protocol.OfferSearchQuery;
import org.example.protocol.OfferSearchResponse;
import org.example.protocol.TravelOntology;

import java.util.List;

@Log
public class AccommodationAgent extends Agent {

    private List<Accommodation> catalog = List.of();

    @Override
    @SuppressWarnings("unchecked")
    protected void setup() {
        Object[] args = getArguments();
        if (args != null && args.length > 0 && args[0] instanceof List<?> list) {
            catalog = (List<Accommodation>) list;
        }

        DfServiceHelper.register(this, DfServiceHelper.SERVICE_ACCOMMODATION, getLocalName());
        addBehaviour(new AccommodationQueryBehaviour());
        log.info(getLocalName() + " activated with " + catalog.size() + " accommodation offers");
    }

    @Override
    protected void takeDown() {
        DfServiceHelper.deregister(this);
    }

    private class AccommodationQueryBehaviour extends CyclicBehaviour {

        private final MessageTemplate template = MessageTemplate.and(
                MessageTemplate.MatchOntology(TravelOntology.NAME),
                MessageTemplate.or(
                        MessageTemplate.MatchPerformative(ACLMessage.REQUEST),
                        MessageTemplate.MatchPerformative(ACLMessage.CFP)
                )
        );

        @Override
        public void action() {
            ACLMessage msg = myAgent.receive(template);
            if (msg == null) {
                block();
                return;
            }
            handleQuery(msg);
        }
    }

    private void handleQuery(ACLMessage msg) {
        OfferSearchQuery query;
        try {
            query = JsonCodec.fromJson(msg.getContent(), OfferSearchQuery.class);
        } catch (JsonParseException e) {
            send(Messages.replyWithReason(msg, ACLMessage.NOT_UNDERSTOOD, "invalid-accommodation-query: " + e.getMessage()));
            return;
        }

        List<Accommodation> matching = catalog.stream()
                .filter(acc -> query.getDestination() == null || acc.getCity().equalsIgnoreCase(query.getDestination()))
                .filter(acc -> query.getMaxHotelPerNightEur() <= 0 || acc.getNightlyPriceEur() <= query.getMaxHotelPerNightEur())
                .filter(acc -> acc.getRating() >= query.getMinHotelRating())
                .filter(acc -> query.getMaxCenterDistanceKm() <= 0 || acc.getDistanceCenterKm() <= query.getMaxCenterDistanceKm())
                .toList();

        if (matching.isEmpty()) {
            send(Messages.replyWithReason(msg, ACLMessage.REFUSE, "no-matching-accommodations"));
            return;
        }

        int replyPerformative = (msg.getPerformative() == ACLMessage.CFP) ? ACLMessage.PROPOSE : ACLMessage.INFORM;
        OfferSearchResponse payload = OfferSearchResponse.builder()
                .requestId(query.getRequestId())
                .providerAgent(getLocalName())
                .accommodations(matching)
                .build();

        send(Messages.reply(msg, replyPerformative, payload));
    }
}