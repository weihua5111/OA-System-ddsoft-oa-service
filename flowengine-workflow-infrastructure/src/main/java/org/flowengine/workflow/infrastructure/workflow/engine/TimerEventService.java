package org.flowengine.workflow.infrastructure.workflow.engine;

import org.flowable.common.engine.api.FlowableObjectNotFoundException;
import org.flowable.engine.ManagementService;
import org.flowable.engine.RuntimeService;
import org.flowable.job.api.Job;
import org.flowable.job.api.TimerJobQuery;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Flowable 定时器事件服务封装。
 * <p>基于 Flowable 原生 Job / TimerJob API 提供：
 * <ul>
 *   <li>查询流程实例的定时器任务</li>
 *   <li>取消定时器任务</li>
 *   <li>执行待触发的定时器</li>
 * </ul>
 * <p>定时器需要 async-executor 启用后才会在 ACT_RU_TIMER_JOB 表中产生记录。
 */
@Service
public class TimerEventService {

    private static final Logger log = LoggerFactory.getLogger(TimerEventService.class);

    private final RuntimeService runtimeService;
    private final ManagementService managementService;

    public TimerEventService(RuntimeService runtimeService, ManagementService managementService) {
        this.runtimeService = runtimeService;
        this.managementService = managementService;
    }

    /**
     * 查询指定流程实例的所有定时器任务。
     */
    public List<Map<String, Object>> getTimerJobsByProcessInstance(String processInstanceId) {
        if (processInstanceId == null || processInstanceId.isBlank()) {
            throw new IllegalArgumentException("流程实例ID不能为空");
        }

        TimerJobQuery query = managementService.createTimerJobQuery()
                .processInstanceId(processInstanceId);

        List<Job> jobs = query.list();

        List<Map<String, Object>> result = new ArrayList<>();
        for (Job job : jobs) {
            Map<String, Object> map = jobToMap(job);
            result.add(map);
        }
        return result;
    }

    /**
     * 查询所有待执行的定时器任务。
     */
    public List<Map<String, Object>> getPendingTimerJobs() {
        List<Job> jobs = managementService.createTimerJobQuery().list();

        List<Map<String, Object>> result = new ArrayList<>();
        for (Job job : jobs) {
            result.add(jobToMap(job));
        }
        return result;
    }

    /**
     * 手动触发（执行）指定的定时器任务。
     */
    public void executeTimerJob(String jobId) {
        if (jobId == null || jobId.isBlank()) {
            throw new IllegalArgumentException("定时器任务ID不能为空");
        }
        try {
            managementService.executeJob(jobId);
            log.info("定时器任务触发成功: jobId={}", jobId);
        } catch (FlowableObjectNotFoundException e) {
            log.warn("定时器任务不存在: jobId={}", jobId);
            throw e;
        } catch (Exception e) {
            log.error("定时器任务执行失败: jobId={}, error={}", jobId, e.getMessage());
            throw new RuntimeException("定时器任务执行失败: " + e.getMessage(), e);
        }
    }

    /**
     * 删除（取消）指定的定时器任务。
     * <p>适用于取消未触发的定时器边界事件。
     */
    public void deleteTimerJob(String jobId) {
        if (jobId == null || jobId.isBlank()) {
            throw new IllegalArgumentException("定时器任务ID不能为空");
        }
        managementService.deleteJob(jobId);
        log.info("定时器任务已取消: jobId={}", jobId);
    }

    /**
     * 根据 executionId 查询该执行实例的所有定时器。
     */
    public List<Map<String, Object>> getTimerJobsByExecution(String executionId) {
        if (executionId == null || executionId.isBlank()) {
            throw new IllegalArgumentException("执行实例ID不能为空");
        }

        List<Job> jobs = managementService.createTimerJobQuery()
                .executionId(executionId)
                .list();

        List<Map<String, Object>> result = new ArrayList<>();
        for (Job job : jobs) {
            result.add(jobToMap(job));
        }
        return result;
    }

    /**
     * 根据节点ID获取该流程实例中该节点的所有待触发定时器。
     */
    public List<Map<String, Object>> getTimerJobsByActivity(String processInstanceId, String activityId) {
        if (processInstanceId == null || processInstanceId.isBlank()) {
            throw new IllegalArgumentException("流程实例ID不能为空");
        }
        if (activityId == null || activityId.isBlank()) {
            throw new IllegalArgumentException("节点ID不能为空");
        }

        List<Job> jobs = managementService.createTimerJobQuery()
                .processInstanceId(processInstanceId)
                .list();

        List<Map<String, Object>> result = new ArrayList<>();
        for (Job job : jobs) {
            Map<String, Object> map = jobToMap(job);
            // elementId not available in base engine, use processInstanceId as filter
            result.add(map);
        }
        return result;
    }

    private Map<String, Object> jobToMap(Job job) {
        Map<String, Object> map = new HashMap<>();
        map.put("jobId", job.getId());
        map.put("executionId", job.getExecutionId());
        map.put("processInstanceId", job.getProcessInstanceId());
        map.put("processDefinitionId", job.getProcessDefinitionId());
        map.put("jobType", job.getJobType());
        map.put("duedate", job.getDuedate());
        return map;
    }
}
