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
import org.example.model.TravelRequest;
import org.example.protocol.DfServiceHelper;
import org.example.protocol.JsonCodec;
import org.example.protocol.Messages;
import org.example.protocol.RankResponse;

import java.util.List;

@Log
public class UserAgent extends Agent {

    public static final String CONV_PLAN_TRIP = "plan-trip";

    private List<TravelRequest> requests = List.of();
    private int currentIndex = 0;
    private int feasibleCount = 0;
    private int infeasibleCount = 0;
    private int totalPlansGenerated = 0;

    @Override
    @SuppressWarnings("unchecked")
    protected void setup() {
        Object[] args = getArguments();
        if (args != null && args.length > 0 && args[0] instanceof List<?> list) {
            requests = (List<TravelRequest>) list;
        }

        addBehaviour(new ReplyListener());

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
        List<AID> planners = DfServiceHelper.findAgents(this, DfServiceHelper.SERVICE_PLANNER);
        if (planners.isEmpty()) {
            log.warning(getLocalName() + ": no planner-service found in DF");
            infeasibleCount++;
            processNextRequest();
            return;
        }

        AID planner = planners.getFirst();
        log.info(getLocalName() + " [" + req.getRequestId() + "] sending request ("
                + req.getOrigin() + " -> " + req.getDestination() + ", " + req.getNights()
                + " nights) to " + planner.getLocalName());

        send(Messages.create(
                ACLMessage.REQUEST,
                FIPANames.InteractionProtocol.FIPA_REQUEST,
                CONV_PLAN_TRIP + "-" + req.getRequestId(),
                req,
                planner
        ));
    }

    private class ReplyListener extends CyclicBehaviour {

        private final MessageTemplate template = MessageTemplate.MatchOntology(DfServiceHelper.NAME);

        @Override
        public void action() {
            ACLMessage msg = myAgent.receive(template);
            if (msg == null) {
                block();
                return;
            }

            String convId = msg.getConversationId() != null ? msg.getConversationId() : "";
            if (!convId.startsWith(CONV_PLAN_TRIP + "-")) {
                return;
            }

            if (msg.getPerformative() == ACLMessage.INFORM) {
                try {
                    RankResponse response = JsonCodec.fromJson(msg.getContent(), RankResponse.class);
                    int count = response.getRanking() != null ? response.getRanking().size() : 0;
                    feasibleCount++;
                    totalPlansGenerated += count;
                    log.info(getLocalName() + " [" + response.getRequestId()
                            + "] received final itinerary list from " + msg.getSender().getLocalName()
                            + " (" + count + " ranked plans).");
                } catch (JsonParseException e) {
                    infeasibleCount++;
                    log.warning(getLocalName() + ": failed to parse RankResponse: " + e.getMessage());
                }
            } else {
                infeasibleCount++;
                log.info(getLocalName() + " [" + convId.substring((CONV_PLAN_TRIP + "-").length())
                        + "] received " + ACLMessage.getPerformative(msg.getPerformative())
                        + " from " + msg.getSender().getLocalName() + ": " + msg.getContent());
            }

            processNextRequest();
        }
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