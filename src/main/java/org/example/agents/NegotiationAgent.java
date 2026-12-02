package org.example.agents;

import jade.core.Agent;
import lombok.extern.java.Log;
import org.example.protocol.DfServiceHelper;

@Log
public class NegotiationAgent extends Agent {

    @Override
    protected void setup() {
        DfServiceHelper.register(this, DfServiceHelper.SERVICE_NEGOTIATION, getLocalName());
        log.info(getLocalName() + " is activated");
    }

    @Override
    protected void takeDown() {
        DfServiceHelper.deregister(this);
    }
}
