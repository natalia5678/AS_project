package org.example;

import jade.core.Profile;
import jade.core.ProfileImpl;
import jade.core.Runtime;
import jade.wrapper.AgentContainer;
import jade.wrapper.StaleProxyException;
import lombok.extern.java.Log;
import org.example.agents.AccommodationAgent;
import org.example.agents.NegotiationAgent;
import org.example.agents.PlannerAgent;
import org.example.agents.RecommendationAgent;
import org.example.agents.TransportAgent;
import org.example.agents.UserAgent;
import org.example.data.CsvDataLoader;
import org.example.model.Accommodation;
import org.example.model.TransportOption;
import org.example.model.TravelRequest;
import org.example.protocol.TravelOntology;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogManager;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

@Log
public class Main {

    public static void main(String[] args) {
        configureLogging();

        List<TransportOption> transports = CsvDataLoader.loadTransportOptions("data/europe_travel_transport.csv");
        List<Accommodation> accommodations = CsvDataLoader.loadAccommodations("data/europe_travel_accommodation.csv");
        List<TravelRequest> allRequests = CsvDataLoader.loadUserRequests("data/europe_travel_user_requests_500.csv");

        int batchLimit = (args.length > 0) ? Integer.parseInt(args[0]) : 10;
        List<TravelRequest> batch = allRequests.subList(0, Math.min(batchLimit, allRequests.size()));

        Runtime rt = Runtime.instance();
        Profile profile = new ProfileImpl();
        profile.setParameter(Profile.MAIN_HOST, "localhost");
        profile.setParameter(Profile.GUI, "false");
        AgentContainer mainContainer = rt.createMainContainer(profile);

        try {
            // Agenci Natalii
            mainContainer.createNewAgent(
                    TravelOntology.AGENT_RECOMMENDATION,
                    RecommendationAgent.class.getName(),
                    null
            ).start();

            mainContainer.createNewAgent(
                    TravelOntology.AGENT_NEGOTIATION,
                    NegotiationAgent.class.getName(),
                    null
            ).start();

            mainContainer.createNewAgent(
                    TravelOntology.AGENT_PLANNER,
                    PlannerAgent.class.getName(),
                    null
            ).start();

            // Twoi agenci dostawców
            int midT = Math.max(1, transports.size() / 2);
            mainContainer.createNewAgent(
                    "transport-1",
                    TransportAgent.class.getName(),
                    new Object[]{transports.subList(0, midT)}
            ).start();

            mainContainer.createNewAgent(
                    "transport-2",
                    TransportAgent.class.getName(),
                    new Object[]{transports.subList(midT, transports.size())}
            ).start();

            int midA = Math.max(1, accommodations.size() / 2);
            mainContainer.createNewAgent(
                    "accommodation-1",
                    AccommodationAgent.class.getName(),
                    new Object[]{accommodations.subList(0, midA)}
            ).start();

            mainContainer.createNewAgent(
                    "accommodation-2",
                    AccommodationAgent.class.getName(),
                    new Object[]{accommodations.subList(midA, accommodations.size())}
            ).start();

            // JADE Sniffer do podglądu wymiany wiadomości
//            mainContainer.createNewAgent(
//                    "sniffer",
//                    "jade.tools.sniffer.Sniffer",
//                    new Object[]{"user-agent;transport-1;transport-2;accommodation-1;accommodation-2;recommendation"}
//            ).start();

            // Twój UserAgent / Batch Runner
            mainContainer.createNewAgent(
                    "user-agent",
                    UserAgent.class.getName(),
                    new Object[]{batch}
            ).start();

        } catch (StaleProxyException e) {
            log.severe("Failed to start JADE agents: " + e.getMessage());
        }
    }

    private static void configureLogging() {
        Logger rootLogger = LogManager.getLogManager().getLogger("");
        for (Handler h : rootLogger.getHandlers()) {
            rootLogger.removeHandler(h);
        }

        DateTimeFormatter timeFmt = DateTimeFormatter.ofPattern("HH:mm:ss");
        Handler cleanHandler = new Handler() {
            @Override
            public void publish(LogRecord record) {
                if (!isLoggable(record)) {
                    return;
                }
                String loggerName = record.getLoggerName();
                String shortName = (loggerName != null && loggerName.contains("."))
                        ? loggerName.substring(loggerName.lastIndexOf('.') + 1)
                        : String.valueOf(loggerName);

                String line = String.format("[%s] [%-7s] [%s] %s%n",
                        LocalTime.now().format(timeFmt),
                        record.getLevel().getName(),
                        shortName,
                        record.getMessage());

                if (record.getLevel().intValue() >= Level.WARNING.intValue()) {
                    System.err.print(line);
                    System.err.flush();
                } else {
                    System.out.print(line);
                    System.out.flush();
                }
            }

            @Override
            public void flush() {
                System.out.flush();
                System.err.flush();
            }

            @Override
            public void close() {
                flush();
            }
        };

        cleanHandler.setLevel(Level.INFO);
        rootLogger.addHandler(cleanHandler);
        rootLogger.setLevel(Level.INFO);
    }
}