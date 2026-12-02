package org.example.data;

import lombok.extern.java.Log;
import org.example.model.Accommodation;
import org.example.model.RankingWeights;
import org.example.model.TransportMode;
import org.example.model.TransportOption;
import org.example.model.TravelRequest;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Log
public final class CsvDataLoader {

    private record CsvRow(Map<String, String> cols) {
    }

    private CsvDataLoader() {
    }

    public static List<TransportOption> loadTransportOptions(String resourceOrPath) {
        List<CsvRow> rows = readCsvRows(resourceOrPath);
        List<TransportOption> result = new ArrayList<>();
        int idx = 1;
        for (CsvRow row : rows) {
            result.add(TransportOption.builder()
                    .optionId(getOrDefault(row, "option_id", "T" + String.format("%04d", idx++)))
                    .mode(TransportMode.fromString(get(row, "mode")))
                    .provider(getOrDefault(row, "provider", "UnknownProvider"))
                    .originCity(getOrDefault(row, "origin_city", ""))
                    .originCountry(getOrDefault(row, "origin_country", ""))
                    .destinationCity(getOrDefault(row, "destination_city", ""))
                    .destinationCountry(getOrDefault(row, "destination_country", ""))
                    .departureTime(getOrDefault(row, "departure_time", "00:00"))
                    .arrivalTime(getOrDefault(row, "arrival_time", "00:00"))
                    .durationMin(parseInt(get(row, "duration_min"), 0))
                    .priceEur(parseDouble(get(row, "price_eur"), 0.0))
                    .transfers(parseInt(get(row, "transfers"), 0))
                    .comfortScore(parseDouble(get(row, "comfort_score"), 3.0))
                    .refundable(parseBoolean(get(row, "refundable")))
                    .build());
        }
        log.info("Loaded " + result.size() + " transport options from " + resourceOrPath);
        return result;
    }

    public static List<Accommodation> loadAccommodations(String resourceOrPath) {
        List<CsvRow> rows = readCsvRows(resourceOrPath);
        List<Accommodation> result = new ArrayList<>();
        int idx = 1;
        for (CsvRow row : rows) {
            result.add(Accommodation.builder()
                    .propertyId(getOrDefault(row, "property_id", "H" + String.format("%04d", idx++)))
                    .propertyName(getOrDefault(row, "property_name", "Property " + idx))
                    .city(getOrDefault(row, "city", ""))
                    .country(getOrDefault(row, "country", ""))
                    .type(getOrDefault(row, "type", "hotel"))
                    .stars(parseInt(get(row, "stars"), 3))
                    .rating(parseDouble(get(row, "rating"), 7.0))
                    .distanceCenterKm(parseDouble(get(row, "distance_center_km"), 2.0))
                    .nightlyPriceEur(parseDouble(get(row, "nightly_price_eur"), 100.0))
                    .breakfastIncluded(parseBoolean(get(row, "breakfast_included")))
                    .freeCancellation(parseBoolean(get(row, "free_cancellation")))
                    .wifi(parseBoolean(get(row, "wifi")))
                    .capacity(parseInt(get(row, "capacity"), 2))
                    .negotiationEnabled(parseBoolean(get(row, "negotiation_enabled")))
                    .maxDiscountPercent(parseInt(get(row, "max_discount_percent"), 0))
                    .build());
        }
        log.info("Loaded " + result.size() + " accommodations from " + resourceOrPath);
        return result;
    }

    public static List<TravelRequest> loadUserRequests(String resourceOrPath) {
        List<CsvRow> rows = readCsvRows(resourceOrPath);
        List<TravelRequest> result = new ArrayList<>();
        int idx = 1;
        for (CsvRow row : rows) {
            result.add(TravelRequest.builder()
                    .requestId(getOrDefault(row, "request_id", "R" + String.format("%04d", idx++)))
                    .origin(getOrDefault(row, "origin", ""))
                    .destination(getOrDefault(row, "destination", ""))
                    .maxTransportEur(parseDouble(get(row, "max_transport_eur"), 200.0))
                    .maxHotelPerNightEur(parseDouble(get(row, "max_hotel_per_night_eur"), 150.0))
                    .nights(parseInt(get(row, "nights"), 3))
                    .preferredMode(TransportMode.fromString(get(row, "preferred_mode")))
                    .maxTransportDurationMin(parseInt(get(row, "max_transport_duration_min"), 360))
                    .minHotelRating(parseDouble(get(row, "min_hotel_rating"), 7.0))
                    .maxCenterDistanceKm(parseDouble(get(row, "max_center_distance_km"), 5.0))
                    .negotiationEnabled(parseBoolean(get(row, "negotiation_enabled")))
                    .weights(RankingWeights.defaults())
                    .build());
        }
        log.info("Loaded " + result.size() + " user requests from " + resourceOrPath);
        return result;
    }

    private static List<CsvRow> readCsvRows(String resourceOrPath) {
        List<CsvRow> rows = new ArrayList<>();
        try (BufferedReader reader = openReader(resourceOrPath)) {
            if (reader == null) {
                log.warning("CSV source not found: " + resourceOrPath);
                return rows;
            }
            String headerLine = reader.readLine();
            if (headerLine == null) {
                return rows;
            }

            char delimiter = (headerLine.split(";").length > headerLine.split(",").length) ? ';' : ',';
            List<String> headers = parseCsvLine(headerLine, delimiter);
            Map<String, Integer> headerIndex = new HashMap<>();
            for (int i = 0; i < headers.size(); i++) {
                headerIndex.put(headers.get(i).trim().toLowerCase(), i);
            }

            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }
                List<String> values = parseCsvLine(line, delimiter);
                Map<String, String> rowMap = new HashMap<>();
                for (Map.Entry<String, Integer> entry : headerIndex.entrySet()) {
                    int col = entry.getValue();
                    rowMap.put(entry.getKey(), col < values.size() ? values.get(col).trim() : "");
                }
                rows.add(new CsvRow(rowMap));
            }
        } catch (IOException e) {
            log.severe("Error reading CSV " + resourceOrPath + ": " + e.getMessage());
        }
        return rows;
    }

    private static BufferedReader openReader(String resourceOrPath) throws IOException {
        Path fsPath = Path.of(resourceOrPath);
        if (Files.exists(fsPath)) {
            return Files.newBufferedReader(fsPath, StandardCharsets.UTF_8);
        }
        String normalized = resourceOrPath.startsWith("/") ? resourceOrPath : "/" + resourceOrPath;
        InputStream is = CsvDataLoader.class.getResourceAsStream(normalized);
        return is != null ? new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8)) : null;
    }

    private static List<String> parseCsvLine(String line, char delimiter) {
        List<String> tokens = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                inQuotes = !inQuotes;
            } else if (c == delimiter && !inQuotes) {
                tokens.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        tokens.add(current.toString());
        return tokens;
    }

    private static String get(CsvRow row, String key) {
        String val = row.cols().get(key.toLowerCase());
        return (val != null && !val.isBlank()) ? val : null;
    }

    private static String getOrDefault(CsvRow row, String key, String defaultVal) {
        String val = get(row, key);
        return val != null ? val : defaultVal;
    }

    private static boolean parseBoolean(String value) {
        if (value == null) {
            return false;
        }
        String v = value.trim().toLowerCase();
        return "yes".equals(v) || "true".equals(v) || "1".equals(v);
    }

    private static double parseDouble(String value, double fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        try {
            return Double.parseDouble(value.replace(",", "."));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static int parseInt(String value, int fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}