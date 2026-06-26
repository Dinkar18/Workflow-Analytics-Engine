package com.wae.execution.service;

import com.wae.common.enums.StepType;
import com.wae.execution.entity.WorkflowStep;
import com.wae.execution.repository.WorkflowStepRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class WorkflowTemplateService {

    private final WorkflowStepRepository stepRepository;

    private static final Map<String, List<StepDef>> TEMPLATES = Map.of(
            "WEATHER", List.of(
                    new StepDef(StepType.FETCH_DATA, "Fetch weather from 5 cities (open-meteo.com)"),
                    new StepDef(StepType.VALIDATE, "Validate API responses"),
                    new StepDef(StepType.TRANSFORM, "Compute insights (hottest/coldest/rainiest)"),
                    new StepDef(StepType.STORE, "Store weather intelligence report")
            ),
            "GITHUB", List.of(
                    new StepDef(StepType.FETCH_DATA, "Fetch repos from GitHub API"),
                    new StepDef(StepType.VALIDATE, "Validate repo data"),
                    new StepDef(StepType.TRANSFORM, "Fetch languages & compute health scores"),
                    new StepDef(StepType.STORE, "Store GitHub analysis report")
            ),
            "COUNTRY", List.of(
                    new StepDef(StepType.FETCH_DATA, "Fetch USD exchange rates (open.er-api.com)"),
                    new StepDef(StepType.VALIDATE, "Validate & fetch EUR cross-rates"),
                    new StepDef(StepType.TRANSFORM, "Analyze strongest/weakest currencies"),
                    new StepDef(StepType.STORE, "Store currency analysis report")
            )
    );

    @Transactional
    public void createStepsForWorkflow(Long workflowId, String template) {
        String key = template != null ? template.toUpperCase() : "WEATHER";
        List<StepDef> defs = TEMPLATES.getOrDefault(key, TEMPLATES.get("WEATHER"));

        for (int i = 0; i < defs.size(); i++) {
            StepDef def = defs.get(i);
            stepRepository.save(WorkflowStep.builder()
                    .workflowId(workflowId)
                    .stepOrder(i + 1)
                    .stepType(def.type())
                    .stepName(def.name())
                    .build());
        }
    }

    public List<String> getAvailableTemplates() {
        return List.copyOf(TEMPLATES.keySet());
    }

    private record StepDef(StepType type, String name) {}
}
