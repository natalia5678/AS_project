package org.example.agents;

import com.google.gson.JsonParseException;
import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;
import lombok.extern.java.Log;
import org.example.model.TransportMode;
import org.example.model.TransportOption;
import org.example.protocol.DfServiceHelper;
import org.example.protocol.JsonCodec;
import org.example.protocol.Messages;
import org.example.protocol.OfferSearchQuery;
import org.example.protocol.OfferSearchResponse;
import org.example.protocol.TravelOntology;

import java.util.List;

@Log
public class TransportAgent extends Agent {

    private List<TransportOption> catalog = List.of();

    @Override
    @SuppressWarnings("unchecked")
    protected void setup() {
        Object[] args = getArguments();
        if (args != null && args.length > 0 && args[0] instanceof List<?> list) {
            catalog = (List<TransportOption>) list;
        }

        DfServiceHelper.register(this, DfServiceHelper.SERVICE_TRANSPORT, getLocalName());
        addBehaviour(new TransportQueryBehaviour());
        log.info(getLocalName() + " activated with " + catalog.size() + " transport offers");
    }

    @Override
    protected void takeDown() {
        DfServiceHelper.deregister(this);
    }

    private class TransportQueryBehaviour extends CyclicBehaviour {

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
            send(Messages.replyWithReason(msg, ACLMessage.NOT_UNDERSTOOD, "invalid-transport-query: " + e.getMessage()));
            return;
        }

        List<TransportOption> matching = catalog.stream()
                .filter(opt -> query.getOrigin() == null || opt.getOriginCity().equalsIgnoreCase(query.getOrigin()))
                .filter(opt -> query.getDestination() == null || opt.getDestinationCity().equalsIgnoreCase(query.getDestination()))
                .filter(opt -> query.getPreferredMode() == null
                        || query.getPreferredMode() == TransportMode.ANY
                        || opt.getMode() == query.getPreferredMode())
                .filter(opt -> query.getMaxTransportEur() <= 0 || opt.getPriceEur() <= query.getMaxTransportEur())
                .filter(opt -> query.getMaxTransportDurationMin() <= 0 || opt.getDurationMin() <= query.getMaxTransportDurationMin())
                .toList();

        if (matching.isEmpty()) {
            send(Messages.replyWithReason(msg, ACLMessage.REFUSE, "no-matching-transport-offers"));
            return;
        }

        int replyPerformative = (msg.getPerformative() == ACLMessage.CFP) ? ACLMessage.PROPOSE : ACLMessage.INFORM;
        OfferSearchResponse payload = OfferSearchResponse.builder()
                .requestId(query.getRequestId())
                .providerAgent(getLocalName())
                .transportOptions(matching)
                .build();

        send(Messages.reply(msg, replyPerformative, payload));
    }
}