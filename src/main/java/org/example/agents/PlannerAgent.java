package org.example.agents;

import com.google.gson.JsonParseException;
import jade.core.AID;
import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.core.behaviours.OneShotBehaviour;
import jade.domain.FIPANames;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;
import lombok.extern.java.Log;
import org.example.protocol.JsonCodec;
import org.example.protocol.Messages;
import org.example.protocol.RankRequest;
import org.example.protocol.RankResponse;
import org.example.protocol.TravelOntology;

// PlannerAgent --REQUEST(RankRequest)--> RecommendationAgent --INFORM(RankResponse)--> PlannerAgent
@Log
public class PlannerAgent extends Agent {

    @Override
    protected void setup() {
        addBehaviour(new ReplyReceiver(this));

        Object[] args = this.getArguments();
        if (args != null && args.length > 0 && args[0] instanceof RankRequest initial) {
            addBehaviour(new OneShotBehaviour(this) {
                @Override
                public void action() {
                    sendRankRequest(initial);
                }
            });
        }
        log.info(getLocalName() + " is activated");
    }

    private void sendRankRequest(RankRequest payload) {
        ACLMessage request = Messages.create(
                ACLMessage.REQUEST,
                FIPANames.InteractionProtocol.FIPA_REQUEST,
                TravelOntology.CONV_RANK_PLANS + "-" + payload.getRequest().getRequestId(),
                payload, //JSON content
                new AID(TravelOntology.AGENT_RECOMMENDATION, AID.ISLOCALNAME)); //Recommendation agent defined as receiver; hardcoded
        send(request);
        log.info(getLocalName() + ": sent REQUEST with " + payload.getPlans().size() + " plans to "
                + TravelOntology.AGENT_RECOMMENDATION);
    }

    private class ReplyReceiver extends CyclicBehaviour { // for messages from agents having data loaded from CSV

        private final MessageTemplate template = MessageTemplate.MatchOntology(TravelOntology.NAME); // any type of mess of ontology

        ReplyReceiver(Agent agent) { super(agent); }

        @Override
        public void action() {
            ACLMessage message = myAgent.receive(template);
            if (message == null) {
                block();
                return;
            }
            String performative = ACLMessage.getPerformative(message.getPerformative());
            if (message.getPerformative() == ACLMessage.INFORM) {
                try {
                    RankResponse response = JsonCodec.fromJson(message.getContent(), RankResponse.class);
                    log.info(getLocalName() + ": received INFORM from " + message.getSender().getLocalName()
                            + " - ranking of " + response.getRanking().size() + " plans for " + response.getRequestId());
                } catch (JsonParseException e) {
                    log.warning(getLocalName() + ": unreadable INFORM: " + e.getMessage());
                }
            } else {
                log.warning(getLocalName() + ": received " + performative + " from " + message.getSender().getLocalName() + ": " + message.getContent());
            }
        }
    }
}