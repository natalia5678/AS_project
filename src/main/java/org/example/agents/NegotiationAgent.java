package org.example.agents;

import jade.core.Agent;
import lombok.extern.java.Log;

@Log
public class NegotiationAgent extends Agent {
    @Override
    protected void setup() {
        log.info(getLocalName() + " is activated");
    }
}
