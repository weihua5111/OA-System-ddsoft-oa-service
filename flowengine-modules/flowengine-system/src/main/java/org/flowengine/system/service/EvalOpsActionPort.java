package org.flowengine.system.service;

import java.util.List;
import java.util.Map;

public interface EvalOpsActionPort {
    Map<String, Object> registerSuite(Map<String, Object> body);
    Map<String, Object> runSuite(String code, String candidateVersion, String traceRef);
    Map<String, Object> replayRun(Long runId);
    Map<String, Object> ciGate(String targetType, String targetVersion);
    List<Map<String, Object>> failures(String status);
    Map<String, Object> simulate(List<Object> historicalEvents);
    Map<String, Object> createRelease(Map<String, Object> body);
    Map<String, Object> advanceRelease(Long planId, String action);
    Map<String, Object> reportMetrics(Long planId, Map<String, Object> candidateMetrics);
    Map<String, Object> routeTraffic(Long planId, String subjectKey);
    Map<String, Object> proposeEvolution(Map<String, Object> body);
    Map<String, Object> approveEvolution(Long proposalId, boolean approved);
}
