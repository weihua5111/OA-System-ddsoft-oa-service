package org.flowengine.system.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.system.service.D5ActionPort;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * D5 24 条 Action 的领域服务统一入口：
 * 按业务域委派确定性子服务，保持扩展层与领域层之间单一端口契约。
 */
@Service
@RequiredArgsConstructor
public class D5ActionService implements D5ActionPort {

    private final D5PmActionService pm;
    private final D5PmRiskActionService pmRisk;
    private final D5TaskActionService task;
    private final D5OkrActionService okr;
    private final D5IndicatorActionService indicator;
    private final D5ReportActionService report;
    private final D5ProjectActionService projectCrud;
    private final D5OkrCrudActionService okrCrud;

    @Override
    public Map<String, Object> queryProjects(String keyword, String status, Integer pageNum, Integer pageSize) {
        return pm.queryProjects(keyword, status, pageNum, pageSize);
    }

    @Override
    public Map<String, Object> draftProjectPlan(String projectName, String description, Long ownerId, String requestKey) {
        return pm.draftProjectPlan(projectName, description, ownerId, requestKey);
    }

    @Override
    public Map<String, Object> transitProjectStatus(Long projectId, String toStatus, String note, String requestKey) {
        return pm.transitProjectStatus(projectId, toStatus, note, requestKey);
    }

    @Override
    public Map<String, Object> queryRisks(Long projectId, String level, String status) {
        return pmRisk.queryRisks(projectId, level, status);
    }

    @Override
    public Map<String, Object> analyzeBudget(Long projectId) {
        return pmRisk.analyzeBudget(projectId);
    }

    @Override
    public Map<String, Object> mitigateRisk(Long riskId, String strategy, String status, String requestKey) {
        return pmRisk.mitigateRisk(riskId, strategy, status, requestKey);
    }

    @Override
    public Map<String, Object> queryTasks(String keyword, String status, Long projectId, Integer pageNum, Integer pageSize) {
        return task.queryTasks(keyword, status, projectId, pageNum, pageSize);
    }

    @Override
    public Map<String, Object> draftTaskBreakdown(Long parentTaskId, String title, String description, String requestKey) {
        return task.draftTaskBreakdown(parentTaskId, title, description, requestKey);
    }

    @Override
    public Map<String, Object> acceptTask(Long taskId, String decision, String comment, String requestKey) {
        return task.acceptTask(taskId, decision, comment, requestKey);
    }

    @Override
    public Map<String, Object> queryOkrs(Long cycleId, String status, String keyword) {
        return okr.queryOkrs(cycleId, status, keyword);
    }

    @Override
    public Map<String, Object> draftOkr(Long cycleId, String title, Long ownerId, String requestKey) {
        return okr.draftOkr(cycleId, title, ownerId, requestKey);
    }

    @Override
    public Map<String, Object> alignOkr(Long objectiveId, Long targetObjectiveId, String relationType, String requestKey) {
        return okr.alignOkr(objectiveId, targetObjectiveId, relationType, requestKey);
    }

    @Override
    public Map<String, Object> queryOkrReviews(Long objectiveId, String reviewType) {
        return okr.queryOkrReviews(objectiveId, reviewType);
    }

    @Override
    public Map<String, Object> suggestOkrScore(Long objectiveId) {
        return okr.suggestOkrScore(objectiveId);
    }

    @Override
    public Map<String, Object> finalizeOkrScore(Long objectiveId, BigDecimal score, String comment, String requestKey) {
        return okr.finalizeOkrScore(objectiveId, score, comment, requestKey);
    }

    @Override
    public Map<String, Object> queryIndicators(String keyword, String domain, String status) {
        return indicator.queryIndicators(keyword, domain, status);
    }

    @Override
    public Map<String, Object> queryIndicatorLineage(String indicatorId, String direction) {
        return indicator.queryIndicatorLineage(indicatorId, direction);
    }

    @Override
    public Map<String, Object> governIndicator(String indicatorId, String status, String caliber, String requestKey) {
        return indicator.governIndicator(indicatorId, status, caliber, requestKey);
    }

    @Override
    public Map<String, Object> askIndicator(String question, String keyword) {
        return indicator.askIndicator(question, keyword);
    }

    @Override
    public Map<String, Object> detectIndicatorAnomaly(String indicatorId, Integer statYear,
                                                      Integer monthNo, BigDecimal threshold) {
        return indicator.detectIndicatorAnomaly(indicatorId, statYear, monthNo, threshold);
    }

    @Override
    public Map<String, Object> retryIngest(Long ingestId, String requestKey) {
        return indicator.retryIngest(ingestId, requestKey);
    }

    @Override
    public Map<String, Object> queryDailyReports(Integer statYear, Long deptId, Integer limit) {
        return report.queryDailyReports(statYear, deptId, limit);
    }

    @Override
    public Map<String, Object> summarizeReport(Long projectId) {
        return report.summarizeReport(projectId);
    }

    @Override
    public Map<String, Object> draftReportSubscription(String indicatorId, String channel,
                                                       String cron, String requestKey) {
        return report.draftReportSubscription(indicatorId, channel, cron, requestKey);
    }

    @Override
    public Map<String, Object> createProject(String name, String description, String plannedStart, String plannedEnd,
                                             String visibility, Long typeId, String requestKey) {
        return projectCrud.createProject(name, description, plannedStart, plannedEnd, visibility, typeId, requestKey);
    }

    @Override
    public Map<String, Object> getProjectDetail(Long id) {
        return projectCrud.getProjectDetail(id);
    }

    @Override
    public Map<String, Object> listProjectFormTemplates(String keyword, Integer limit) {
        return projectCrud.listProjectFormTemplates(keyword, limit);
    }

    @Override
    public Map<String, Object> createProjectIssue(Long projectId, String title, String description, String issueType,
                                                  String priority, String targetDate, String requestKey) {
        return projectCrud.createProjectIssue(projectId, title, description, issueType, priority, targetDate, requestKey);
    }

    @Override
    public Map<String, Object> listProjectIssues(Long projectId, String keyword, Integer limit) {
        return projectCrud.listProjectIssues(projectId, keyword, limit);
    }

    @Override
    public Map<String, Object> listProjects(String keyword, Integer limit) {
        return projectCrud.listProjects(keyword, limit);
    }

    @Override
    public Map<String, Object> addProjectMember(Long projectId, Long userId, String roleCode, String requestKey) {
        return projectCrud.addProjectMember(projectId, userId, roleCode, requestKey);
    }

    @Override
    public Map<String, Object> listProjectMembers(Long id) {
        return projectCrud.listProjectMembers(id);
    }

    @Override
    public Map<String, Object> listProjectMilestones(Long id) {
        return projectCrud.listProjectMilestones(id);
    }

    @Override
    public Map<String, Object> listProjectRisks(Long id) {
        return projectCrud.listProjectRisks(id);
    }

    @Override
    public Map<String, Object> listProjectStages(Long id) {
        return projectCrud.listProjectStages(id);
    }

    @Override
    public Map<String, Object> updateProject(Long id, String name, String description, Integer version,
                                             String requestKey) {
        return projectCrud.updateProject(id, name, description, version, requestKey);
    }

    @Override
    public Map<String, Object> createOkrCheckin(Long krId, BigDecimal currentValue, String confidence,
                                                String progressDesc, Long planId, Long taskId, String requestKey) {
        return okrCrud.createOkrCheckin(krId, currentValue, confidence, progressDesc, planId, taskId, requestKey);
    }

    @Override
    public Map<String, Object> listOkrCheckins(Long objectiveId, Long krId, Integer limit) {
        return okrCrud.listOkrCheckins(objectiveId, krId, limit);
    }

    @Override
    public Map<String, Object> listOkrCycles() {
        return okrCrud.listOkrCycles();
    }

    @Override
    public Map<String, Object> deleteOkrObjective(Long id, String requestKey) {
        return okrCrud.deleteOkrObjective(id, requestKey);
    }

    @Override
    public Map<String, Object> getOkrDetail(Long id) {
        return okrCrud.getOkrDetail(id);
    }

    @Override
    public Map<String, Object> createOkrKeyResult(Long objectiveId, String title, String description, String unit,
                                                  BigDecimal startValue, BigDecimal targetValue,
                                                  BigDecimal currentValue, String requestKey) {
        return okrCrud.createOkrKeyResult(objectiveId, title, description, unit, startValue, targetValue,
                currentValue, requestKey);
    }

    @Override
    public Map<String, Object> listOkrKeyResults(Long objectiveId) {
        return okrCrud.listOkrKeyResults(objectiveId);
    }

    @Override
    public Map<String, Object> updateOkrKeyResult(Long krId, String title, BigDecimal currentValue, String status,
                                                  String confidence, String requestKey) {
        return okrCrud.updateOkrKeyResult(krId, title, currentValue, status, confidence, requestKey);
    }

    @Override
    public Map<String, Object> createOkrObjective(String title, String description, Long cycleId, BigDecimal weight,
                                                  String requestKey) {
        return okrCrud.createOkrObjective(title, description, cycleId, weight, requestKey);
    }

    @Override
    public Map<String, Object> listOkrObjectives(Integer limit) {
        return okrCrud.listOkrObjectives(limit);
    }

    @Override
    public Map<String, Object> createOkrPlan(Long objectiveId, Long krId, String title, String description,
                                             String startDate, String endDate, List<Map<String, Object>> tasks,
                                             String requestKey) {
        return okrCrud.createOkrPlan(objectiveId, krId, title, description, startDate, endDate, tasks, requestKey);
    }

    @Override
    public Map<String, Object> listOkrPlans(Long objectiveId) {
        return okrCrud.listOkrPlans(objectiveId);
    }

    @Override
    public Map<String, Object> listOkrReviews(String keyword, Integer limit) {
        return okrCrud.listOkrReviews(keyword, limit);
    }

    @Override
    public Map<String, Object> updateOkrObjective(Long id, String title, String description, String status,
                                                  Integer progress, String requestKey) {
        return okrCrud.updateOkrObjective(id, title, description, status, progress, requestKey);
    }
}
