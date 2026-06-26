package com.wae.execution.pipeline;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;
import java.util.Map;

/**
 * Currency & Exchange Rate Pipeline
 * Fetches live exchange rates from open.er-api.com (free, no auth)
 * Computes conversions, strongest/weakest currencies, rate changes.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CountryPipeline {

    private final WebClient.Builder webClientBuilder;
    private final ObjectMapper mapper;

    private static final String[] CURRENCIES = {"EUR", "GBP", "JPY", "INR", "AUD", "CAD", "CNY", "BRL", "CHF", "KRW"};

    @CircuitBreaker(name = "workflowExecution", fallbackMethod = "fetchFallback")
    public JsonNode fetchCountryData(Map<String, String> params) {
        String base = params.getOrDefault("base", "USD");
        log.info("  Fetching exchange rates (base={})...", base);

        WebClient client = webClientBuilder.baseUrl("https://open.er-api.com").build();
        String response = client.get()
                .uri("/v6/latest/" + base)
                .retrieve()
                .bodyToMono(String.class)
                .timeout(Duration.ofSeconds(10))
                .block();

        try {
            return mapper.readTree(response);
        } catch (Exception e) {
            throw new RuntimeException("Failed to parse exchange rate response: " + e.getMessage());
        }
    }

    @CircuitBreaker(name = "workflowExecution", fallbackMethod = "exchangeFallback")
    public JsonNode fetchExchangeRates() {
        // Fetch EUR-based rates for comparison
        log.info("  Fetching EUR-based rates for cross-comparison...");
        WebClient client = webClientBuilder.baseUrl("https://open.er-api.com").build();
        String response = client.get()
                .uri("/v6/latest/EUR")
                .retrieve()
                .bodyToMono(String.class)
                .timeout(Duration.ofSeconds(10))
                .block();
        try {
            return mapper.readTree(response);
        } catch (Exception e) {
            return mapper.createObjectNode();
        }
    }

    public JsonNode transformData(JsonNode usdRates, JsonNode eurRates) {
        ObjectNode result = mapper.createObjectNode();
        ArrayNode currencies = mapper.createArrayNode();

        JsonNode usdRateMap = usdRates.has("rates") ? usdRates.get("rates") : mapper.createObjectNode();
        JsonNode eurRateMap = eurRates.has("rates") ? eurRates.get("rates") : mapper.createObjectNode();

        String strongest = "", weakest = "";
        double minRate = Double.MAX_VALUE, maxRate = 0;

        for (String code : CURRENCIES) {
            if (!usdRateMap.has(code)) continue;

            ObjectNode entry = mapper.createObjectNode();
            double rateVsUsd = usdRateMap.get(code).asDouble();
            double rateVsEur = eurRateMap.has(code) ? eurRateMap.get(code).asDouble() : 0;

            entry.put("currency", code);
            entry.put("ratePerUSD", Math.round(rateVsUsd * 10000.0) / 10000.0);
            entry.put("ratePerEUR", Math.round(rateVsEur * 10000.0) / 10000.0);
            entry.put("usd100Buys", Math.round(100 * rateVsUsd * 100.0) / 100.0);

            currencies.add(entry);

            if (rateVsUsd < minRate) { minRate = rateVsUsd; strongest = code; }
            if (rateVsUsd > maxRate) { maxRate = rateVsUsd; weakest = code; }
        }

        result.set("currencies", currencies);
        ObjectNode insights = mapper.createObjectNode();
        insights.put("baseCurrency", "USD");
        insights.put("currenciesAnalyzed", currencies.size());
        insights.put("strongestVsUSD", strongest + " (1 USD = " + Math.round(minRate * 10000.0) / 10000.0 + ")");
        insights.put("weakestVsUSD", weakest + " (1 USD = " + Math.round(maxRate * 100.0) / 100.0 + ")");
        insights.put("lastUpdated", usdRates.has("time_last_update_utc") ? usdRates.get("time_last_update_utc").asText() : "unknown");
        result.set("insights", insights);

        return result;
    }

    @SuppressWarnings("unused")
    private JsonNode fetchFallback(Map<String, String> params, Throwable t) {
        throw new RuntimeException("Exchange rate API unavailable: " + t.getMessage());
    }

    @SuppressWarnings("unused")
    private JsonNode exchangeFallback(Throwable t) {
        return mapper.createObjectNode();
    }
}
