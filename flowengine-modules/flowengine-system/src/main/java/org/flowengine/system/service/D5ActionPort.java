package org.flowengine.system.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * D5 AI 原生执行层领域端口：50 条 Action（24 条 d5xxxx.* + 26 条 project.* 与 okr.*）的单一业务语义入口。
 *
 * <p>读操作统一返回 {@code {items:[...], count:N}}，草稿与命令操作返回结构化结果；
 * 写操作在此校验必填项、前置状态与幂等键，事务内落库并写 Outbox 标准事件。
 */
public interface D5ActionPort {

    Map<String, Object> queryProjects(String keyword, String status, Integer pageNum, Integer pageSize);

    Map<String, Object> draftProjectPlan(String projectName, String description, Long ownerId, String requestKey);

    Map<String, Object> transitProjectStatus(Long projectId, String toStatus, String note, String requestKey);

    Map<String, Object> queryRisks(Long projectId, String level, String status);

    Map<String, Object> analyzeBudget(Long projectId);

    Map<String, Object> mitigateRisk(Long riskId, String strategy, String status, String requestKey);

    Map<String, Object> queryTasks(String keyword, String status, Long projectId, Integer pageNum, Integer pageSize);

    Map<String, Object> draftTaskBreakdown(Long parentTaskId, String title, String description, String requestKey);

    Map<String, Object> acceptTask(Long taskId, String decision, String comment, String requestKey);

    Map<String, Object> queryOkrs(Long cycleId, String status, String keyword);

    Map<String, Object> draftOkr(Long cycleId, String title, Long ownerId, String requestKey);

    Map<String, Object> alignOkr(Long objectiveId, Long targetObjectiveId, String relationType, String requestKey);

    Map<String, Object> queryOkrReviews(Long objectiveId, String reviewType);

    Map<String, Object> suggestOkrScore(Long objectiveId);

    Map<String, Object> finalizeOkrScore(Long objectiveId, BigDecimal score, String comment, String requestKey);

    Map<String, Object> queryIndicators(String keyword, String domain, String status);

    Map<String, Object> queryIndicatorLineage(String indicatorId, String direction);

    Map<String, Object> governIndicator(String indicatorId, String status, String caliber, String requestKey);

    Map<String, Object> askIndicator(String question, String keyword);

    Map<String, Object> detectIndicatorAnomaly(String indicatorId, Integer statYear, Integer monthNo, BigDecimal threshold);

    Map<String, Object> retryIngest(Long ingestId, String requestKey);

    Map<String, Object> queryDailyReports(Integer statYear, Long deptId, Integer limit);

    Map<String, Object> summarizeReport(Long projectId);

    Map<String, Object> draftReportSubscription(String indicatorId, String channel, String cron, String requestKey);

    // ==================== project.* (12) ====================

    Map<String, Object> createProject(String name, String description, String plannedStart, String plannedEnd,
                                      String visibility, Long typeId, String requestKey);

    Map<String, Object> getProjectDetail(Long id);

    Map<String, Object> listProjectFormTemplates(String keyword, Integer limit);

    Map<String, Object> createProjectIssue(Long projectId, String title, String description, String issueType,
                                           String priority, String targetDate, String requestKey);

    Map<String, Object> listProjectIssues(Long projectId, String keyword, Integer limit);

    Map<String, Object> listProjects(String keyword, Integer limit);

    Map<String, Object> addProjectMember(Long projectId, Long userId, String roleCode, String requestKey);

    Map<String, Object> listProjectMembers(Long id);

    Map<String, Object> listProjectMilestones(Long id);

    Map<String, Object> listProjectRisks(Long id);

    Map<String, Object> listProjectStages(Long id);

    Map<String, Object> updateProject(Long id, String name, String description, Integer version, String requestKey);

    // ==================== okr.* (14) ====================

    Map<String, Object> createOkrCheckin(Long krId, BigDecimal currentValue, String confidence, String progressDesc,
                                         Long planId, Long taskId, String requestKey);

    Map<String, Object> listOkrCheckins(Long objectiveId, Long krId, Integer limit);

    Map<String, Object> listOkrCycles();

    Map<String, Object> deleteOkrObjective(Long id, String requestKey);

    Map<String, Object> getOkrDetail(Long id);

    Map<String, Object> createOkrKeyResult(Long objectiveId, String title, String description, String unit,
                                           BigDecimal startValue, BigDecimal targetValue, BigDecimal currentValue,
                                           String requestKey);

    Map<String, Object> listOkrKeyResults(Long objectiveId);

    Map<String, Object> updateOkrKeyResult(Long krId, String title, BigDecimal currentValue, String status,
                                           String confidence, String requestKey);

    Map<String, Object> createOkrObjective(String title, String description, Long cycleId, BigDecimal weight,
                                           String requestKey);

    Map<String, Object> listOkrObjectives(Integer limit);

    Map<String, Object> createOkrPlan(Long objectiveId, Long krId, String title, String description,
                                      String startDate, String endDate, List<Map<String, Object>> tasks,
                                      String requestKey);

    Map<String, Object> listOkrPlans(Long objectiveId);

    Map<String, Object> listOkrReviews(String keyword, Integer limit);

    Map<String, Object> updateOkrObjective(Long id, String title, String description, String status,
                                           Integer progress, String requestKey);
}
