package org.example.agents;

import com.google.gson.JsonParseException;
import jade.core.AID;
import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.core.behaviours.TickerBehaviour;
import jade.domain.FIPANames;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;
import lombok.extern.java.Log;
import org.example.protocol.JsonCodec;
import org.example.protocol.Messages;
import org.example.protocol.RankRequest;
import org.example.protocol.RankResponse;
import org.example.protocol.DfServiceHelper;
import java.util.List;

// PlannerAgent --REQUEST(RankRequest)--> RecommendationAgent --INFORM(RankResponse)--> PlannerAgent
// Currently doesn't handle message exchange with UserAgent
@Log
public class PlannerAgent extends Agent {

    private static final int MAX_DF_ATTEMPTS = 20;
    private static final long DF_RETRY_MS = 250;

    private RankRequest initialRequest;

    @Override
    protected void setup() {
        DfServiceHelper.register(this, DfServiceHelper.SERVICE_PLANNER, getLocalName());
        addBehaviour(new ReplyReceiver(this));

        Object[] args = getArguments();
        if (args != null && args.length > 0 && args[0] instanceof RankRequest initial) {
            this.initialRequest = initial;
            addBehaviour(new FindRecommendationAndSendRankRequest(this, DF_RETRY_MS));
        }
        log.info(getLocalName() + " is activated");
    }

    @Override
    protected void takeDown() {
        DfServiceHelper.deregister(this);
    }

    private class FindRecommendationAndSendRankRequest extends TickerBehaviour {
        private int i = 0;

        FindRecommendationAndSendRankRequest(Agent a, long period) {
            super(a, period);
        }

        @Override
        protected void onTick() {
            i++;
            List<AID> found = DfServiceHelper.findAgents(myAgent, DfServiceHelper.SERVICE_RECOMMENDATION);
            if (!found.isEmpty()) {
                log.info(getLocalName() + ": found " + found.size() + " recommendation agent(s) via DF");
                sendRankRequest(initialRequest, found.getFirst());
                stop();
            } else if (i >= MAX_DF_ATTEMPTS) {
                log.severe(getLocalName() + ": no recommendation-service found in DF after " + i + " attempts");
                stop();
            }
        }
    }

    private void sendRankRequest(RankRequest payload, AID recommendation) {
        send(Messages.create(
                ACLMessage.REQUEST,
                FIPANames.InteractionProtocol.FIPA_REQUEST,
                DfServiceHelper.CONV_RANK_PLANS + "-" + payload.getRequest().getRequestId(),
                payload,
                recommendation));
        log.info(getLocalName() + ": sent REQUEST with " + payload.getPlans().size() + " plans to " + recommendation.getLocalName());
    }

    private class ReplyReceiver extends CyclicBehaviour {

        private final MessageTemplate template = MessageTemplate.MatchOntology(DfServiceHelper.NAME);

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
                    log.info(getLocalName() + ": received INFORM from " + message.getSender().getLocalName() + " - ranking of " + response.getRanking().size() + " plans for " + response.getRequestId());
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