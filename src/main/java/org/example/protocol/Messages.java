package org.example.protocol;

import jade.core.AID;
import jade.lang.acl.ACLMessage;
import lombok.experimental.UtilityClass;

@UtilityClass
public class Messages {

    public ACLMessage create(int performative, String protocol, String conversationId, Object payload, AID... receivers) {
        ACLMessage message = new ACLMessage(performative);
        for (AID receiver : receivers) {
            message.addReceiver(receiver);
        }
        message.setProtocol(protocol);
        message.setConversationId(conversationId);
        message.setOntology(DfServiceHelper.NAME);
        message.setLanguage(DfServiceHelper.LANGUAGE_JSON);
        if (payload != null) message.setContent(JsonCodec.toJson(payload));
        return message;
    }

    public ACLMessage reply(ACLMessage request, int performative, Object payload) {
        ACLMessage reply = request.createReply();
        reply.setPerformative(performative);
        reply.setOntology(DfServiceHelper.NAME);
        reply.setLanguage(DfServiceHelper.LANGUAGE_JSON);
        if (payload != null) reply.setContent(JsonCodec.toJson(payload));
        return reply;
    }

    // utilized generally if JSON is invalid or empty (NOT_UNDERSTAND/REFUSE perf)
    public ACLMessage replyWithReason(ACLMessage request, int performative, String reason) {
        ACLMessage reply = reply(request, performative, null);
        reply.setContent(reason);
        return reply;
    }
}
