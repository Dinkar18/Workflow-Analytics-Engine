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
import java.util.*;

/**
 * Weather Intelligence Pipeline
 * Calls open-meteo.com (free, no auth) to fetch weather for multiple cities,
 * then computes insights (hottest/coldest/rainiest city).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WeatherPipeline {

    private final WebClient.Builder webClientBuilder;
    private final ObjectMapper mapper;

    // Cities with their coordinates
    private static final List<Map<String, Object>> CITIES = List.of(
            Map.of("name", "New York", "lat", 40.71, "lon", -74.01),
            Map.of("name", "London", "lat", 51.51, "lon", -0.13),
            Map.of("name", "Tokyo", "lat", 35.68, "lon", 139.69),
            Map.of("name", "Mumbai", "lat", 19.08, "lon", 72.88),
            Map.of("name", "Sydney", "lat", -33.87, "lon", 151.21)
    );

    @CircuitBreaker(name = "workflowExecution", fallbackMethod = "fetchFallback")
    public JsonNode fetchWeatherData(Map<String, String> params) {
        WebClient client = webClientBuilder.baseUrl("https://api.open-meteo.com").build();
        ArrayNode results = mapper.createArrayNode();

        for (Map<String, Object> city : CITIES) {
            log.info("  Fetching weather for {}...", city.get("name"));
            String response = client.get()
                    .uri(u -> u.path("/v1/forecast")
                            .queryParam("latitude", city.get("lat"))
                            .queryParam("longitude", city.get("lon"))
                            .queryParam("current", "temperature_2m,relative_humidity_2m,wind_speed_10m,weather_code")
                            .queryParam("daily", "temperature_2m_max,temperature_2m_min,precipitation_sum")
                            .queryParam("timezone", "auto")
                            .queryParam("forecast_days", 3)
                            .build())
                    .retrieve()
                    .bodyToMono(String.class)
                    .timeout(Duration.ofSeconds(10))
                    .block();

            ObjectNode cityResult = mapper.createObjectNode();
            cityResult.put("city", (String) city.get("name"));
            try {
                cityResult.set("data", mapper.readTree(response));
            } catch (Exception e) {
                cityResult.put("error", e.getMessage());
            }
            results.add(cityResult);
        }
        return results;
    }

    public JsonNode transformData(JsonNode rawData) {
        ObjectNode result = mapper.createObjectNode();
        ArrayNode cities = mapper.createArrayNode();

        String hottest = "", coldest = "";
        double maxTemp = Double.MIN_VALUE, minTemp = Double.MAX_VALUE;
        double totalPrecip = 0;

        for (JsonNode entry : rawData) {
            String city = entry.get("city").asText();
            JsonNode data = entry.get("data");
            if (data == null || data.has("error")) continue;

            JsonNode current = data.get("current");
            double temp = current.get("temperature_2m").asDouble();
            double humidity = current.get("relative_humidity_2m").asDouble();
            double wind = current.get("wind_speed_10m").asDouble();

            JsonNode daily = data.get("daily");
            double precipSum = 0;
            for (JsonNode p : daily.get("precipitation_sum")) precipSum += p.asDouble();

            ObjectNode cityNode = mapper.createObjectNode();
            cityNode.put("city", city);
            cityNode.put("temperature", temp);
            cityNode.put("humidity", humidity);
            cityNode.put("windSpeed", wind);
            cityNode.put("precipitation3Day", Math.round(precipSum * 10.0) / 10.0);
            cities.add(cityNode);

            if (temp > maxTemp) { maxTemp = temp; hottest = city; }
            if (temp < minTemp) { minTemp = temp; coldest = city; }
            totalPrecip += precipSum;
        }

        result.set("cities", cities);
        ObjectNode insights = mapper.createObjectNode();
        insights.put("hottestCity", hottest);
        insights.put("hottestTemp", maxTemp);
        insights.put("coldestCity", coldest);
        insights.put("coldestTemp", minTemp);
        insights.put("totalPrecipitation", Math.round(totalPrecip * 10.0) / 10.0);
        insights.put("citiesAnalyzed", cities.size());
        result.set("insights", insights);

        return result;
    }

    @SuppressWarnings("unused")
    private JsonNode fetchFallback(Map<String, String> params, Throwable t) {
        throw new RuntimeException("Weather API unavailable after retries: " + t.getMessage());
    }
}
