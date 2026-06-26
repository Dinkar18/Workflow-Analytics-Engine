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
 * GitHub Repo Analyzer Pipeline
 * Fetches public repos of a user, gets languages + commit stats, scores and ranks them.
 * Uses GitHub API (60 req/hr unauthenticated — real rate-limiting scenario).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class GitHubPipeline {

    private final WebClient.Builder webClientBuilder;
    private final ObjectMapper mapper;

    @CircuitBreaker(name = "workflowExecution", fallbackMethod = "fetchFallback")
    public JsonNode fetchRepos(Map<String, String> params) {
        String username = params.getOrDefault("username", "torvalds");
        log.info("  Fetching repos for GitHub user: {}...", username);

        WebClient client = webClientBuilder.baseUrl("https://api.github.com").build();
        String response = client.get()
                .uri("/users/" + username + "/repos?sort=updated&per_page=10")
                .header("Accept", "application/vnd.github.v3+json")
                .retrieve()
                .bodyToMono(String.class)
                .timeout(Duration.ofSeconds(15))
                .block();
        try {
            return mapper.readTree(response);
        } catch (Exception e) {
            throw new RuntimeException("Failed to parse GitHub response: " + e.getMessage());
        }
    }

    @CircuitBreaker(name = "workflowExecution", fallbackMethod = "languageFallback")
    public JsonNode fetchLanguages(String repoFullName) {
        WebClient client = webClientBuilder.baseUrl("https://api.github.com").build();
        String response = client.get()
                .uri("/repos/" + repoFullName + "/languages")
                .header("Accept", "application/vnd.github.v3+json")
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

    public JsonNode transformData(JsonNode repos, Map<String, JsonNode> languagesMap) {
        ObjectNode result = mapper.createObjectNode();
        ArrayNode analyzed = mapper.createArrayNode();

        int totalStars = 0, totalForks = 0;

        for (JsonNode repo : repos) {
            if (repo.get("fork").asBoolean()) continue;

            ObjectNode entry = mapper.createObjectNode();
            String name = repo.get("name").asText();
            entry.put("name", name);
            entry.put("fullName", repo.get("full_name").asText());
            entry.put("description", repo.has("description") && !repo.get("description").isNull() ? repo.get("description").asText() : "");
            entry.put("stars", repo.get("stargazers_count").asInt());
            entry.put("forks", repo.get("forks_count").asInt());
            entry.put("openIssues", repo.get("open_issues_count").asInt());
            entry.put("language", repo.has("language") && !repo.get("language").isNull() ? repo.get("language").asText() : "Unknown");

            // Add languages breakdown
            JsonNode langs = languagesMap.get(repo.get("full_name").asText());
            if (langs != null) {
                entry.set("languages", langs);
            }

            // Compute a "health score" based on stars, forks, issues ratio
            int stars = repo.get("stargazers_count").asInt();
            int forks = repo.get("forks_count").asInt();
            int issues = repo.get("open_issues_count").asInt();
            double score = (stars * 2.0 + forks * 3.0) / Math.max(issues + 1, 1);
            entry.put("healthScore", Math.round(score * 10.0) / 10.0);

            analyzed.add(entry);
            totalStars += stars;
            totalForks += forks;
        }

        result.set("repos", analyzed);
        ObjectNode insights = mapper.createObjectNode();
        insights.put("reposAnalyzed", analyzed.size());
        insights.put("totalStars", totalStars);
        insights.put("totalForks", totalForks);
        insights.put("avgStars", analyzed.size() > 0 ? totalStars / analyzed.size() : 0);
        result.set("insights", insights);

        return result;
    }

    @SuppressWarnings("unused")
    private JsonNode fetchFallback(Map<String, String> params, Throwable t) {
        throw new RuntimeException("GitHub API unavailable (rate limit?): " + t.getMessage());
    }

    @SuppressWarnings("unused")
    private JsonNode languageFallback(String repoFullName, Throwable t) {
        return mapper.createObjectNode();
    }
}
