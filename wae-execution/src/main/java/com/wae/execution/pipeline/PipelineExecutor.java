package com.wae.execution.pipeline;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wae.execution.entity.ProcessingResult;
import com.wae.execution.entity.WorkflowStep;
import com.wae.execution.repository.ProcessingResultRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Orchestrates pipeline step execution by delegating to the correct pipeline implementation.
 * Maintains intermediate state between steps.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PipelineExecutor {

    private final WeatherPipeline weatherPipeline;
    private final GitHubPipeline githubPipeline;
    private final CountryPipeline countryPipeline;
    private final ProcessingResultRepository resultRepository;
    private final ObjectMapper mapper;

    // Per-workflow intermediate data (cleared after completion)
    private final ConcurrentHashMap<Long, Map<String, JsonNode>> pipelineState = new ConcurrentHashMap<>();

    public void executeStep(WorkflowStep step, String template, Map<String, String> params, Long workflowDbId) throws Exception {
        Map<String, JsonNode> state = pipelineState.computeIfAbsent(workflowDbId, k -> new HashMap<>());

        switch (template.toUpperCase()) {
            case "WEATHER" -> executeWeatherStep(step, params, state);
            case "GITHUB" -> executeGithubStep(step, params, state);
            case "COUNTRY" -> executeCountryStep(step, params, state);
            default -> throw new RuntimeException("Unknown pipeline template: " + template);
        }

        // If this is the last step (STORE/NOTIFY), persist result
        if (step.getStepType().name().equals("STORE")) {
            JsonNode finalData = state.get("transformed");
            if (finalData != null) {
                ProcessingResult result = ProcessingResult.builder()
                        .workflowId(workflowDbId)
                        .summaryJson(mapper.writeValueAsString(finalData))
                        .totalTimeMs(0) // will be set by ExecutionService
                        .build();
                // Delete old result if re-running
                resultRepository.findByWorkflowId(workflowDbId).ifPresent(resultRepository::delete);
                resultRepository.save(result);
            }
            pipelineState.remove(workflowDbId);
        }
    }

    private void executeWeatherStep(WorkflowStep step, Map<String, String> params, Map<String, JsonNode> state) throws Exception {
        switch (step.getStepType()) {
            case FETCH_DATA -> state.put("raw", weatherPipeline.fetchWeatherData(params));
            case VALIDATE -> {
                JsonNode raw = state.get("raw");
                if (raw == null || raw.isEmpty()) throw new RuntimeException("No weather data fetched");
                log.info("  Validated: {} cities with data", raw.size());
            }
            case TRANSFORM -> state.put("transformed", weatherPipeline.transformData(state.get("raw")));
            case STORE -> log.info("  Stored weather intelligence report");
            case NOTIFY -> log.info("  Report ready for viewing");
        }
    }

    private void executeGithubStep(WorkflowStep step, Map<String, String> params, Map<String, JsonNode> state) throws Exception {
        switch (step.getStepType()) {
            case FETCH_DATA -> state.put("repos", githubPipeline.fetchRepos(params));
            case VALIDATE -> {
                JsonNode repos = state.get("repos");
                if (repos == null || repos.isEmpty()) throw new RuntimeException("No repos found for user");
                log.info("  Validated: {} repos found", repos.size());
            }
            case TRANSFORM -> {
                // Fetch languages for top repos
                JsonNode repos = state.get("repos");
                Map<String, JsonNode> languagesMap = new HashMap<>();
                int count = 0;
                for (JsonNode repo : repos) {
                    if (count++ >= 5) break; // Limit to avoid rate limiting
                    String fullName = repo.get("full_name").asText();
                    log.info("  Fetching languages for {}...", fullName);
                    languagesMap.put(fullName, githubPipeline.fetchLanguages(fullName));
                    Thread.sleep(500); // Rate limit courtesy
                }
                state.put("transformed", githubPipeline.transformData(repos, languagesMap));
            }
            case STORE -> log.info("  Stored GitHub analysis report");
            case NOTIFY -> log.info("  Report ready for viewing");
        }
    }

    private void executeCountryStep(WorkflowStep step, Map<String, String> params, Map<String, JsonNode> state) throws Exception {
        switch (step.getStepType()) {
            case FETCH_DATA -> state.put("usdRates", countryPipeline.fetchCountryData(params));
            case VALIDATE -> {
                JsonNode usdRates = state.get("usdRates");
                if (usdRates == null || !usdRates.has("rates")) throw new RuntimeException("Failed to fetch exchange rates");
                log.info("  Validated: {} currencies available", usdRates.get("rates").size());
                state.put("eurRates", countryPipeline.fetchExchangeRates());
            }
            case TRANSFORM -> state.put("transformed", countryPipeline.transformData(state.get("usdRates"), state.get("eurRates")));
            case STORE -> log.info("  Stored currency analysis report");
            case NOTIFY -> log.info("  Report ready for viewing");
        }
    }
}
