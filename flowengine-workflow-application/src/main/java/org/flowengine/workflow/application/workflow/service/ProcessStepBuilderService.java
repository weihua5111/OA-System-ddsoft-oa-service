package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowable.bpmn.converter.BpmnXMLConverter;
import org.flowable.bpmn.model.BpmnModel;
import org.flowable.bpmn.model.FlowElement;
import org.flowable.bpmn.model.Process;
import org.flowable.bpmn.model.SequenceFlow;
import org.flowable.bpmn.model.StartEvent;
import org.flowable.bpmn.model.UserTask;
import org.flowable.common.engine.api.FlowableException;
import org.flowable.common.engine.api.io.InputStreamProvider;
import org.flowable.task.api.history.HistoricTaskInstance;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstStepMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowModelMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstStepPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowModelPO;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.ZoneId;
import java.util.*;

/**
 * 流程步骤构建服务
 * 负责前端步骤列表的构建和 BPMN 解析
 * 
 * 开发时间：2026-09-05
 * 作者：陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProcessStepBuilderService {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    
    private final InstStepMapper instStepMapper;
    private final FlowableEngineService flowableEngineService;
    private final WorkflowModelMapper workflowModelMapper;

    /**
     * 构建前端步骤列表
     * 
     * @param po 流程实例PO
     * @return 前端步骤列表
     */
    public List<Map<String, Object>> buildStepsForFrontend(InstInfoPO po) {
        List<Map<String, Object>> result = new ArrayList<>();
        
        if (po == null || po.getInstId() == null) {
            return result;
        }

        // 1. 解析模型得到所有步骤定义
        List<Map<String, String>> modelSteps = parseAllStepsFromModel(po);
        if (modelSteps.isEmpty()) {
            // 降级：使用实例步骤
            return buildStepsFromInstStepOnly(po);
        }

        // 2. 加载实例步骤
        List<InstStepPO> instSteps = instStepMapper.selectByInstId(po.getInstId());
        Map<String, InstStepPO> instStepMap = new LinkedHashMap<>();
        for (InstStepPO step : instSteps) {
            if (step.getStepId() != null) {
                instStepMap.put(step.getStepId(), step);
            }
        }

        // 3. 补充 Flowable 历史任务
        Map<String, HistoricTaskInstance> flowableStepMap = new LinkedHashMap<>();
        if (po.getInstId() != null && instStepMap.size() < modelSteps.size()) {
            try {
                String procInstId = flowableEngineService.findProcInstIdByBusinessKey(po.getInstId());
                if (procInstId == null || procInstId.isBlank()) {
                    procInstId = po.getInstId();
                }
                
                var historicTasks = flowableEngineService.listHistoricTasks(procInstId);
                if (historicTasks != null) {
                    for (var ht : historicTasks) {
                        if (ht.getTaskDefinitionKey() != null) {
                            flowableStepMap.put(ht.getTaskDefinitionKey(), ht);
                        }
                    }
                    
                    // 同步历史任务到实例步骤
                    syncFlowableHistoryToInstStep(po, historicTasks);
                }
            } catch (Exception e) {
                log.warn("补充 Flowable 历史任务失败: {}", e.getMessage());
            }
        }

        // 4. 合并输出
        int idx = 0;
        for (Map<String, String> def : modelSteps) {
            String stepDefId = def.get("key");
            String stepName = def.get("label");
            InstStepPO inst = instStepMap.get(stepDefId);

            Map<String, Object> mapped = new LinkedHashMap<>();
            if (inst != null) {
                // 使用实例步骤数据
                mapped.put("id", inst.getStepInstanceId());
                mapped.put("instanceId", inst.getInstId());
                mapped.put("stepDefinitionId", inst.getStepId());
                mapped.put("name", inst.getStepName() != null ? inst.getStepName() : stepName);
                mapped.put("index", inst.getSortNo() != null ? inst.getSortNo() : idx);
                mapped.put("status", inst.getDealTime() == null ? "process" : "finish");
                mapped.put("assigneeId", inst.getDealUser());
                mapped.put("startTime", inst.getReceiveTime() != null ? 
                        inst.getReceiveTime().format(DATE_FORMATTER) : null);
                mapped.put("endTime", inst.getDealTime() != null ? 
                        inst.getDealTime().format(DATE_FORMATTER) : null);
                mapped.put("dealTime", inst.getDealTime() != null ? 
                        inst.getDealTime().format(DATE_FORMATTER) : null);
                mapped.put("clickFlag", inst.getDealUser() == null || inst.getDealUser().isBlank());
            } else {
                // 使用 Flowable 历史数据
                var flowTask = flowableStepMap.get(stepDefId);
                if (flowTask != null) {
                    mapped.put("id", flowTask.getId());
                    mapped.put("instanceId", po.getInstId());
                    mapped.put("stepDefinitionId", flowTask.getTaskDefinitionKey());
                    mapped.put("name", flowTask.getName() != null ? flowTask.getName() : stepName);
                    mapped.put("index", idx);
                    mapped.put("status", flowTask.getEndTime() == null ? "process" : "finish");
                    mapped.put("assigneeId", flowTask.getAssignee());
                    mapped.put("startTime", flowTask.getStartTime() != null ? 
                            flowTask.getStartTime().toInstant().atZone(ZoneId.systemDefault())
                                    .toLocalDateTime().format(DATE_FORMATTER) : null);
                    mapped.put("endTime", flowTask.getEndTime() != null ? 
                            flowTask.getEndTime().toInstant().atZone(ZoneId.systemDefault())
                                    .toLocalDateTime().format(DATE_FORMATTER) : null);
                    mapped.put("dealTime", flowTask.getEndTime() != null ? 
                            flowTask.getEndTime().toInstant().atZone(ZoneId.systemDefault())
                                    .toLocalDateTime().format(DATE_FORMATTER) : null);
                    mapped.put("clickFlag", flowTask.getAssignee() == null || flowTask.getAssignee().isBlank());
                } else {
                    // 未到达的步骤
                    mapped.put("id", stepDefId);
                    mapped.put("instanceId", po.getInstId());
                    mapped.put("stepDefinitionId", stepDefId);
                    mapped.put("name", stepName);
                    mapped.put("index", idx);
                    mapped.put("status", "wait");
                    mapped.put("assigneeId", null);
                    mapped.put("startTime", null);
                    mapped.put("endTime", null);
                    mapped.put("dealTime", null);
                    mapped.put("clickFlag", false);
                }
            }
            
            // 填充默认字段
            mapped.put("opinion", null);
            mapped.put("approvalResult", null);
            mapped.put("needSignature", false);
            mapped.put("needStamp", false);
            mapped.put("stampUrl", null);
            mapped.put("stepUserFlag", false);
            mapped.put("hideFormFlag", false);
            mapped.put("hideFlag", false);
            mapped.put("assigneeName", null);
            
            result.add(mapped);
            idx++;
        }

        return result;
    }

    /**
     * 从模型解析所有步骤
     * 
     * @param po 流程实例PO
     * @return 步骤定义列表
     */
    private List<Map<String, String>> parseAllStepsFromModel(InstInfoPO po) {
        List<Map<String, String>> steps = new ArrayList<>();
        if (po == null) {
            return steps;
        }

        // 优先使用 BPMN 快照
        String snapshotXml = po.getBpmnXmlSnapshot();
        if (snapshotXml != null && !snapshotXml.isBlank()) {
            return parseStepsFromBpmnXml(snapshotXml);
        }

        // 从模型表查询
        String modelKey = po.getProcKey();
        if (modelKey == null || modelKey.isBlank()) {
            if (po.getProcId() != null && po.getProcId().contains(":")) {
                modelKey = po.getProcId().split(":")[0];
            }
            if (modelKey == null || modelKey.isBlank()) {
                return steps;
            }
        }

        try {
            var model = workflowModelMapper.selectByModelKeyAndVersion(modelKey, po.getProcVersion());
            if (model == null) {
                model = workflowModelMapper.selectLatestByModelKey(modelKey);
            }
            if (model == null) {
                return steps;
            }

            String bpmnXml = extractBpmnXml(model);
            if (bpmnXml != null && !bpmnXml.isBlank()) {
                return parseStepsFromBpmnXml(bpmnXml);
            }
        } catch (Exception e) {
            log.warn("从模型解析步骤失败: {}", e.getMessage());
        }

        return steps;
    }

    /**
     * 从 BPMN XML 解析步骤
     * 
     * @param bpmnXml BPMN XML 字符串
     * @return 步骤列表
     */
    private List<Map<String, String>> parseStepsFromBpmnXml(String bpmnXml) {
        if (bpmnXml == null || bpmnXml.isBlank()) {
            return new ArrayList<>();
        }

        // 优先使用 BpmnModel 解析
        try {
            List<Map<String, String>> bpmnModelSteps = parseStepsByBpmnModel(bpmnXml);
            if (!bpmnModelSteps.isEmpty()) {
                return bpmnModelSteps;
            }
        } catch (Exception e) {
            log.warn("BpmnModel 解析失败，回退到正则实现: {}", e.getMessage());
        }

        // 回退到正则实现
        return parseStepsFromBpmnXmlByRegex(bpmnXml);
    }

    /**
     * 使用 BpmnModel 解析步骤
     * 
     * @param bpmnXml BPMN XML 字符串
     * @return 步骤列表
     */
    private List<Map<String, String>> parseStepsByBpmnModel(String bpmnXml) {
        List<Map<String, String>> steps = new ArrayList<>();
        BpmnXMLConverter converter = new BpmnXMLConverter();

        InputStreamProvider provider = () -> new java.io.ByteArrayInputStream(
                bpmnXml.getBytes(java.nio.charset.StandardCharsets.UTF_8));

        BpmnModel model;
        try {
            model = converter.convertToBpmnModel(provider, false, false);
        } catch (FlowableException fe) {
            log.warn("Flowable 解析 BPMN 异常: {}", fe.getMessage());
            return steps;
        }
        
        if (model == null || model.getProcesses() == null || model.getProcesses().isEmpty()) {
            return steps;
        }

        Process mainProcess = model.getProcesses().get(0);
        if (mainProcess == null || mainProcess.getFlowElements() == null) {
            return steps;
        }

        // 查找所有 StartEvent
        List<StartEvent> startEvents = new ArrayList<>();
        for (FlowElement fe : mainProcess.getFlowElements()) {
            if (fe instanceof StartEvent) {
                startEvents.add((StartEvent) fe);
            }
        }
        if (startEvents.isEmpty()) {
            log.warn("主流程没有 StartEvent: processId={}", mainProcess.getId());
            return steps;
        }

        // BFS 遍历收集 UserTask
        Set<String> visited = new LinkedHashSet<>();
        ArrayDeque<FlowElement> queue = new ArrayDeque<>();

        for (StartEvent start : startEvents) {
            queue.add(start);
            visited.add(start.getId());
        }

        int safetyLimit = 10000;
        int processed = 0;
        while (!queue.isEmpty() && processed < safetyLimit) {
            FlowElement current = queue.poll();
            processed++;

            List<SequenceFlow> outgoing = getOutgoingFlows(current);
            if (outgoing == null) continue;

            for (SequenceFlow sf : outgoing) {
                FlowElement target = sf.getTargetFlowElement();
                if (target == null) continue;
                String tid = target.getId();
                if (tid == null || visited.contains(tid)) continue;

                if (target instanceof UserTask) {
                    visited.add(tid);
                    Map<String, String> step = new LinkedHashMap<>();
                    step.put("key", tid);
                    String label = target.getName();
                    step.put("label", label == null ? "" : label);
                    steps.add(step);
                    queue.add(target);
                } else if (target instanceof org.flowable.bpmn.model.EndEvent) {
                    visited.add(tid);
                } else {
                    visited.add(tid);
                    queue.add(target);
                }
            }
        }

        if (processed >= safetyLimit) {
            log.warn("BFS 触达安全限制: processId={}", mainProcess.getId());
        }

        return steps;
    }

    /**
     * 获取节点的输出流
     * 
     * @param current 当前节点
     * @return 输出流列表
     */
    private List<SequenceFlow> getOutgoingFlows(FlowElement current) {
        if (current instanceof org.flowable.bpmn.model.Activity) {
            return ((org.flowable.bpmn.model.Activity) current).getOutgoingFlows();
        } else if (current instanceof org.flowable.bpmn.model.Gateway) {
            return ((org.flowable.bpmn.model.Gateway) current).getOutgoingFlows();
        } else if (current instanceof StartEvent) {
            return ((StartEvent) current).getOutgoingFlows();
        } else if (current instanceof SequenceFlow) {
            return Collections.singletonList((SequenceFlow) current);
        } else if (current instanceof org.flowable.bpmn.model.Event) {
            return ((org.flowable.bpmn.model.Event) current).getOutgoingFlows();
        }
        return null;
    }

    /**
     * 使用正则解析步骤（兜底方案）
     * 
     * @param bpmnXml BPMN XML 字符串
     * @return 步骤列表
     */
    private List<Map<String, String>> parseStepsFromBpmnXmlByRegex(String bpmnXml) {
        List<Map<String, String>> steps = new ArrayList<>();
        java.util.regex.Pattern elementPattern = java.util.regex.Pattern.compile(
                "<(bpmn:)?(userTask|task|serviceTask|manualTask)([^>]*)",
                java.util.regex.Pattern.CASE_INSENSITIVE);
        java.util.regex.Matcher m = elementPattern.matcher(bpmnXml);
        Set<String> seen = new LinkedHashSet<>();
        
        while (m.find()) {
            String attrs = m.group(3);
            String id = extractAttr(attrs, "bpmn:id");
            if (id == null || id.isBlank()) id = extractAttr(attrs, "id");
            if (id == null || id.isBlank()) id = extractAttr(attrs, "bpmnID");
            String name = extractAttr(attrs, "bpmn:name");
            if (name == null || name.isBlank()) name = extractAttr(attrs, "name");
            
            if (id == null || id.isBlank() || seen.contains(id)) continue;
            seen.add(id);
            
            Map<String, String> step = new LinkedHashMap<>();
            step.put("key", id);
            step.put("label", name == null ? "" : name);
            steps.add(step);
        }
        
        return steps;
    }

    /**
     * 提取属性值
     * 
     * @param attrs 属性字符串
     * @param attrName 属性名
     * @return 属性值
     */
    private String extractAttr(String attrs, String attrName) {
        java.util.regex.Pattern p = java.util.regex.Pattern.compile(
                "\\b" + attrName + "=\"([^\"]+)\"", java.util.regex.Pattern.CASE_INSENSITIVE);
        java.util.regex.Matcher m = p.matcher(attrs);
        return m.find() ? m.group(1) : null;
    }

    /**
     * 从模型提取 BPMN XML
     * 
     * @param model 模型PO
     * @return BPMN XML 字符串
     */
    private String extractBpmnXml(WorkflowModelPO model) {
        String bpmnXml = model.getBpmnXml();
        if (bpmnXml != null && !bpmnXml.isBlank()) return bpmnXml;
        
        String editorJson = model.getModelEditorJson();
        if (editorJson == null || editorJson.isBlank()) return null;
        
        String trimmed = editorJson.trim();
        if (trimmed.startsWith("<?xml") || trimmed.startsWith("<definitions") || trimmed.startsWith("<bpmn:definitions")) {
            return trimmed;
        }
        if (trimmed.startsWith("{")) {
            try {
                Map<String, Object> json = new com.fasterxml.jackson.databind.ObjectMapper().readValue(editorJson, Map.class);
                Object xml = json.get("bpmnXml");
                if (xml != null && xml.toString().startsWith("<")) {
                    return xml.toString();
                }
            } catch (Exception e) {
                log.warn("解析 model_editor_json 失败: {}", e.getMessage());
            }
        }
        return null;
    }

    /**
     * 仅基于实例步骤构建列表（降级方案）
     * 
     * @param po 流程实例PO
     * @return 步骤列表
     */
    private List<Map<String, Object>> buildStepsFromInstStepOnly(InstInfoPO po) {
        List<InstStepPO> instSteps = instStepMapper.selectByInstId(po.getInstId());
        List<Map<String, Object>> result = new ArrayList<>();
        
        for (InstStepPO step : instSteps) {
            Map<String, Object> mapped = new LinkedHashMap<>();
            mapped.put("id", step.getStepInstanceId());
            mapped.put("instanceId", step.getInstId());
            mapped.put("stepDefinitionId", step.getStepId());
            mapped.put("name", step.getStepName());
            mapped.put("index", step.getSortNo());
            mapped.put("status", step.getDealTime() == null ? "process" : "finish");
            mapped.put("assigneeId", step.getDealUser());
            mapped.put("startTime", step.getReceiveTime() != null ? 
                    step.getReceiveTime().format(DATE_FORMATTER) : null);
            mapped.put("endTime", step.getDealTime() != null ? 
                    step.getDealTime().format(DATE_FORMATTER) : null);
            mapped.put("dealTime", step.getDealTime() != null ? 
                    step.getDealTime().format(DATE_FORMATTER) : null);
            mapped.put("clickFlag", step.getDealUser() == null || step.getDealUser().isBlank());
            mapped.put("opinion", null);
            mapped.put("approvalResult", null);
            mapped.put("needSignature", false);
            mapped.put("needStamp", false);
            mapped.put("stampUrl", null);
            mapped.put("stepUserFlag", false);
            mapped.put("hideFormFlag", false);
            mapped.put("hideFlag", false);
            mapped.put("assigneeName", null);
            result.add(mapped);
        }
        
        return result;
    }

    /**
     * 同步 Flowable 历史任务到实例步骤
     * 
     * @param po 流程实例PO
     * @param historicTasks 历史任务列表
     */
    private void syncFlowableHistoryToInstStep(InstInfoPO po, List<HistoricTaskInstance> historicTasks) {
        if (po == null || po.getInstId() == null || historicTasks == null || historicTasks.isEmpty()) {
            return;
        }

        // 加载已有实例步骤
        List<InstStepPO> existing = instStepMapper.selectByInstId(po.getInstId());
        Map<String, InstStepPO> existingMap = new HashMap<>();
        for (InstStepPO step : existing) {
            if (step.getStepId() != null) {
                existingMap.put(step.getStepId(), step);
            }
        }

        int sortNo = existing.size() + 1;
        for (HistoricTaskInstance ht : historicTasks) {
            String stepId = ht.getTaskDefinitionKey();
            if (stepId == null) continue;

            InstStepPO old = existingMap.get(stepId);
            if (old != null && old.getDealTime() != null) {
                continue; // 已同步过
            }

            try {
                if (old == null) {
                    // 新增
                    InstStepPO ins = new InstStepPO();
                    ins.setStepInstanceId(UUID.randomUUID().toString().replace("-", ""));
                    ins.setInstId(po.getInstId());
                    ins.setProcId(po.getProcId());
                    ins.setStepId(stepId);
                    ins.setStepName(ht.getName() != null ? ht.getName() : stepId);
                    ins.setSortNo(sortNo++);
                    if (ht.getStartTime() != null) {
                        ins.setReceiveTime(LocalDateTime.ofInstant(ht.getStartTime().toInstant(), ZoneId.systemDefault()));
                    }
                    if (ht.getEndTime() != null) {
                        ins.setDealTime(LocalDateTime.ofInstant(ht.getEndTime().toInstant(), ZoneId.systemDefault()));
                        ins.setDealUser(ht.getAssignee());
                    } else {
                        ins.setDealUser(ht.getAssignee());
                    }
                    ins.setDelFlag(0);
                    instStepMapper.insertIfAbsent(ins);
                } else {
                    // 更新
                    if (ht.getEndTime() != null && old.getDealTime() == null) {
                        InstStepPO upd = new InstStepPO();
                        upd.setId(old.getId());
                        upd.setDealTime(LocalDateTime.ofInstant(ht.getEndTime().toInstant(), ZoneId.systemDefault()));
                        if (ht.getAssignee() != null) {
                            upd.setDealUser(ht.getAssignee());
                        }
                        instStepMapper.updateById(upd);
                    }
                }
            } catch (Exception e) {
                log.warn("同步历史任务失败: stepId={}, error={}", stepId, e.getMessage());
            }
        }
    }
}
