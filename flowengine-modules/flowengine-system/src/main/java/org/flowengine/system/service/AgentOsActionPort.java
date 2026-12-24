package org.flowengine.system.service;

import java.util.List;
import java.util.Map;

/** Agent OS 端口：任务 DAG、规划、Supervisor/Critic、重规划、取消与恢复。 */
public interface AgentOsActionPort {
    Map<String, Object> createTask(String taskType, String intent, String goal, Map<String, Object> inputs, Integer maxSteps, Map<String, Object> budgets);
    Map<String, Object> executeTask(Long taskId);
    Map<String, Object> getTask(Long taskId);
    List<Map<String, Object>> listTasks(String status);
    Map<String, Object> cancelTask(Long taskId);
    Map<String, Object> resumeTask(Long taskId, boolean approved, String comment);
    Map<String, Object> replanTask(Long taskId, String reason);
    List<Map<String, Object>> trace(String correlationId);
    Map<String, Object> getBudget(Long taskId);
    List<Map<String, Object>> deadLetters(String status);
    Map<String, Object> replayDeadLetter(Long deadId);
}
