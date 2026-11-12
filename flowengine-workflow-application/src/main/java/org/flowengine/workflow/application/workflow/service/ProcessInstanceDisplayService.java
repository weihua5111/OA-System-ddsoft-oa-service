package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.annotation.CQRSQueryService;
import org.flowengine.workflow.application.workflow.vo.InstInfoVO;
import org.flowengine.workflow.domain.model.instance.InstStepDetail;
import org.flowengine.workflow.domain.model.instance.ProcessInstance;
import org.flowengine.workflow.domain.repository.InstStepQueryRepository;
import org.flowengine.workflow.domain.repository.ProcessInstanceRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 流程实例展示服务
 * 负责流程实例的展示相关功能
 * 
 * 开发时间：2026-09-05
 * 作者：chenweihua
 * 说明：此服务使用 CQRS 模式，跨表读步骤数据统一走 domain 的 InstStepQueryRepository 端口，
 *       不再直接依赖 InstStepMapper。
 */
@Slf4j
@Service
@RequiredArgsConstructor
@CQRSQueryService(reason = "包含跨表查询（流程时间线展示），步骤数据走 InstStepQueryRepository 端口")
public class ProcessInstanceDisplayService {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    
    private final ProcessInstanceRepository processInstanceRepository;
    private final FlowableEngineGateway flowableEngineGateway;
    private final InstStepQueryRepository instStepQueryRepository;
    private final ProcessOperateLogService processOperateLogService;

    /**
     * 获取流程时间线
     * 
     * @param instId 流程实例ID
     * @return 时间线数据
     */
    public List<Map<String, Object>> getTimeline(String instId) {
        log.info("获取流程时间线: instId={}", instId);
        
        if (instId == null || instId.isBlank()) {
            return List.of();
        }

        ProcessInstance instance = processInstanceRepository.findById(instId).orElse(null);
        if (instance == null) {
            return List.of();
        }

        List<Map<String, Object>> timeline = new ArrayList<>();

        // 添加开始节点
        Map<String, Object> start = new HashMap<>();
        start.put("type", "start");
        start.put("time", instance.getStartTime());
        start.put("user", instance.getStartUserId());
        start.put("title", "流程发起");
        timeline.add(start);

        // 添加步骤节点
        List<InstStepDetail> steps = instStepQueryRepository.findByInstId(instId);
        for (InstStepDetail step : steps) {
            Map<String, Object> item = new HashMap<>();
            item.put("type", step.getDealTime() == null ? "todo" : "done");
            item.put("stepId", step.getStepId());
            item.put("stepName", step.getStepName());
            item.put("user", step.getDealUser());
            item.put("receiveTime", step.getReceiveTime());
            item.put("dealTime", step.getDealTime());
            timeline.add(item);
        }

        // 添加结束节点。仓储回转的 status 是数字串（1=申请中 2=执行中，
        // 与 ProcessInstanceManagementInfraService 对齐），领域语义常量是 "RUNNING"，
        // 两套口径都要认，否则运行中实例会被误加「流程结束」节点。
        String status = instance.getStatus();
        boolean active = "1".equals(status) || "2".equals(status)
                || ProcessInstance.STATUS_RUNNING.equals(status);
        if (!active) {
            Map<String, Object> end = new HashMap<>();
            end.put("type", "end");
            end.put("time", instance.getEndTime());
            end.put("status", instance.getStatus());
            end.put("title", "流程结束");
            timeline.add(end);
        }

        return timeline;
    }

    /**
     * 获取流程进度SVG
     * 
     * @param instId 流程实例ID
     * @return SVG字符串
     */
    public String getTrace(String instId) {
        log.info("获取流程进度: instId={}", instId);
        
        if (instId == null || instId.isBlank()) {
            log.warn("流程实例ID为空");
            return "";
        }
        
        try {
            return flowableEngineGateway.getProcessTraceSvg(instId);
        } catch (Exception e) {
            log.error("获取流程进度失败: instId={}", instId, e);
            return "";
        }
    }

    /**
     * 获取紧急程度
     * 
     * @param instId 流程实例ID
     * @return 紧急程度
     */
    public String getUrgency(String instId) {
        ProcessInstance instance = processInstanceRepository.findById(instId)
                .orElseThrow(() -> new WorkflowBusinessException("流程实例不存在 " + instId));
        return instance.getUrgency() != null ? instance.getUrgency() : "通用";
    }

    /**
     * 更新紧急程度
     * 
     * @param instId 流程实例ID
     * @param urgency 紧急程度
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateUrgency(String instId, String urgency) {
        log.info("更新紧急程度: instId={}, urgency={}", instId, urgency);
        
        ProcessInstance instance = processInstanceRepository.findById(instId)
                .orElseThrow(() -> new WorkflowBusinessException("流程实例不存在 " + instId));
        
        String oldUrgency = instance.getUrgency();
        instance.setUrgency(urgency);
        processInstanceRepository.update(instance);

        // 记录操作日志
        try {
            processOperateLogService.addInstOperateLog(
                    instId, null, null,
                    "UPDATE_URGENCY",
                    getCurrentUserId(), getCurrentUserId(),
                    "更新紧急程度：" + oldUrgency + " → " + urgency,
                    null, null, null,
                    String.format("{\"old\":\"%s\",\"new\":\"%s\"}", 
                            oldUrgency != null ? oldUrgency : "", urgency));
        } catch (Exception e) {
            log.warn("记录操作日志失败: instId={}, error={}", instId, e.getMessage());
        }
    }

    /**
     * 更新工作名称
     * 
     * @param instId 流程实例ID
     * @param workName 工作名称
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateWorkName(String instId, String workName) {
        log.info("更新工作名称: instId={}, workName={}", instId, workName);
        
        ProcessInstance instance = processInstanceRepository.findById(instId)
                .orElseThrow(() -> new WorkflowBusinessException("流程实例不存在 " + instId));
        
        String oldName = instance.getName();
        instance.setName(workName);
        processInstanceRepository.update(instance);

        // 记录操作日志
        try {
            processOperateLogService.addInstOperateLog(
                    instId, null, null,
                    "UPDATE_WORK_NAME",
                    getCurrentUserId(), getCurrentUserId(),
                    "更新工作名称：" + oldName + " → " + workName,
                    null, null, null,
                    String.format("{\"old\":\"%s\",\"new\":\"%s\"}", 
                            oldName != null ? oldName : "", workName));
        } catch (Exception e) {
            log.warn("记录操作日志失败: instId={}, error={}", instId, e.getMessage());
        }
    }

    /**
     * 获取关联标题
     * 
     * @param stepId 步骤ID
     * @param procId 流程定义ID
     * @param instId 实例ID
     * @return 关联标题
     */
    public String getTitle(String stepId, String procId, String instId) {
        log.info("获取关联标题: stepId={}, procId={}, instId={}", stepId, procId, instId);
        
        if (instId != null && !instId.isBlank()) {
            return processInstanceRepository.findById(instId)
                    .map(ProcessInstance::getName)
                    .orElse(null);
        }
        return "流程标题";
    }

    /**
     * 获取关联流程列表
     * 
     * @param instId 实例ID
     * @return 关联流程列表
     */
    public List<InstInfoVO> getRelatedInstList(String instId) {
        log.info("获取关联流程列表: instId={}", instId);
        
        if (instId == null || instId.isBlank()) {
            return List.of();
        }

        ProcessInstance current = processInstanceRepository.findById(instId).orElse(null);
        if (current == null) {
            return List.of();
        }

        // 按同发起人+同流程定义返回最近实例
        List<ProcessInstance> related = processInstanceRepository.findByStarterAndProcKey(
                current.getStartUserId(), current.getProcessDefinitionKey(), 20);
        
        return org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter.INSTANCE
                .toInstInfoVOListFromDomain(related);
    }

    /**
     * 获取当前用户ID
     * 
     * @return 用户ID
     */
    private String getCurrentUserId() {
        try {
            return cn.dev33.satoken.stp.StpUtil.getLoginIdAsString();
        } catch (Exception e) {
            log.warn("获取当前用户ID失败: {}", e.getMessage());
            return null;
        }
    }
}
