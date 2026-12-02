package org.example.agents;

import com.google.gson.JsonParseException;
import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;
import lombok.extern.java.Log;
import org.example.model.RankedPlan;
import org.example.protocol.JsonCodec;
import org.example.protocol.Messages;
import org.example.protocol.RankRequest;
import org.example.protocol.RankResponse;
import org.example.model.RankedPlan;
import org.example.protocol.DfServiceHelper;
import java.util.ArrayList;
import java.util.List;


// REQUEST(RankRequest) -> INFORM(RankResponse)  |  NOT-UNDERSTOOD (bad content)  |  REFUSE (no plans)
@Log
public class RecommendationAgent extends Agent {

    @Override
    protected void setup() {
        DfServiceHelper.register(this, DfServiceHelper.SERVICE_RECOMMENDATION, getLocalName());
        addBehaviour(new RankingRequestHandler(this));
        log.info(getLocalName() + " is activated");
    }

    @Override
    protected void takeDown() {
        DfServiceHelper.deregister(this);
    }

    private class RankingRequestHandler extends CyclicBehaviour { // called as long as agent exists

        private final MessageTemplate filteredMess = MessageTemplate.and(
                MessageTemplate.MatchOntology(DfServiceHelper.NAME),
                MessageTemplate.MatchPerformative(ACLMessage.REQUEST)
        );

        RankingRequestHandler(Agent agent) {
            super(agent);
        }

        @Override
        public void action() {
            ACLMessage request = myAgent.receive(filteredMess); // take next matching mess
            if (request == null) {
                block();
                return;
            }
            rankAndReply(request);
        }
    }

    private void rankAndReply(ACLMessage request) {
        RankRequest payload;
        try {
            payload = JsonCodec.fromJson(request.getContent(), RankRequest.class);
            if (payload == null || payload.getRequest() == null) {
                throw new JsonParseException("missing request");
            }
        } catch (JsonParseException e) {
            send(Messages.replyWithReason(request, ACLMessage.NOT_UNDERSTOOD, "rank-request-is-not-understood: " + e.getMessage()));
            return;
        }
        if (payload.getPlans() == null || payload.getPlans().isEmpty()) {
            send(Messages.replyWithReason(request, ACLMessage.REFUSE, "no-travel-plans-to-rank"));
            return;
        }

        log.info(getLocalName() + " received " + payload.getPlans().size() + " plans from " + request.getSender().getLocalName());
        List<RankedPlan> ranking = new ArrayList<>();
        for (int i = 0; i < payload.getPlans().size(); i++) {
            // no scoring engine yet; ranking based on pos on the list
            ranking.add(new RankedPlan(i + 1, payload.getPlans().get(i), null));
        }
        send(Messages.reply(request, ACLMessage.INFORM, new RankResponse(payload.getRequest().getRequestId(), ranking)));
    }
}
