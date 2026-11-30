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

/**
 * Checkpoint 1: the Planner is "Agent A" of the minimum demonstration.
 * <pre>
 *   PlannerAgent --REQUEST(RankRequest)--> RecommendationAgent --INFORM(RankResponse)--> PlannerAgent
 * </pre>
 * If an object of type {@link RankRequest} is passed as the first start-up argument, a OneShotBehaviour sends it;
 * a CyclicBehaviour receives and logs whatever comes back.
 * Checkpoint 2: join of candidate offers, relaxation, DF discovery, search tasks, negotiation, re-ranking.
 */
@Log
public class PlannerAgent extends Agent {

    @Override
    protected void setup() {
        addBehaviour(new ReplyReceiver(this));

        Object[] args = getArguments();
        if (args != null && args.length > 0 && args[0] instanceof RankRequest initial) {
            addBehaviour(new OneShotBehaviour(this) {
                @Override
                public void action() {
                    sendRankRequest(initial);
                }
            });
        }
        log.info(getLocalName() + " is ready");
    }

    private void sendRankRequest(RankRequest payload) {
        ACLMessage request = Messages.create(
                ACLMessage.REQUEST,
                FIPANames.InteractionProtocol.FIPA_REQUEST,
                TravelOntology.CONV_RANK_PLANS + "-" + payload.getRequest().getRequestId(),
                payload,
                new AID(TravelOntology.AGENT_RECOMMENDATION, AID.ISLOCALNAME));
        send(request);
        log.info(getLocalName() + ": sent REQUEST with " + payload.getPlans().size() + " plans to "
                + TravelOntology.AGENT_RECOMMENDATION);
    }

    /** CyclicBehaviour: receives answers of the RecommendationAgent. */
    private class ReplyReceiver extends CyclicBehaviour {

        private final MessageTemplate template = MessageTemplate.MatchOntology(TravelOntology.NAME);

        ReplyReceiver(Agent agent) {
            super(agent);
        }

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
                log.warning(getLocalName() + ": received " + performative + " from "
                        + message.getSender().getLocalName() + ": " + message.getContent());
            }
        }
    }
}