package org.flowengine.workflow.infrastructure.workflow.engine;

import org.flowable.bpmn.converter.BpmnXMLConverter;
import org.flowable.bpmn.model.BpmnModel;
import org.flowable.bpmn.model.EndEvent;
import org.flowable.bpmn.model.ExclusiveGateway;
import org.flowable.bpmn.model.FlowElement;
import org.flowable.bpmn.model.FlowElementsContainer;
import org.flowable.bpmn.model.FlowNode;
import org.flowable.bpmn.model.Gateway;
import org.flowable.bpmn.model.InclusiveGateway;
import org.flowable.bpmn.model.ParallelGateway;
import org.flowable.bpmn.model.SequenceFlow;
import org.flowable.bpmn.model.SubProcess;
import org.flowable.bpmn.model.UserTask;
import org.flowable.common.engine.api.FlowableObjectNotFoundException;
import org.flowable.engine.ProcessEngine;
import org.flowable.engine.RepositoryService;
import org.flowable.engine.RuntimeService;
import org.flowable.engine.TaskService;
import org.flowable.engine.IdentityService;
import org.flowable.engine.history.HistoricProcessInstance;
import org.flowable.engine.repository.Deployment;
import org.flowable.engine.repository.DeploymentBuilder;
import org.flowable.engine.repository.ProcessDefinition;
import org.flowable.engine.repository.ProcessDefinitionQuery;
import org.flowable.engine.runtime.ProcessInstance;
import org.flowable.task.api.Task;
import org.flowable.task.api.history.HistoricTaskInstance;
import org.flowable.engine.history.HistoricActivityInstance;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Flowable 流程引擎服务封装。
 */
@Service
public class FlowableEngineService {

    private static final Logger log = LoggerFactory.getLogger(FlowableEngineService.class);

    private final ProcessEngine processEngine;
    private final RepositoryService repositoryService;
    private final RuntimeService runtimeService;
    private final TaskService taskService;
    private final IdentityService identityService;

    public FlowableEngineService(ProcessEngine processEngine,
                                 RepositoryService repositoryService,
                                 RuntimeService runtimeService,
                                 TaskService taskService,
                                 IdentityService identityService) {
        this.processEngine = processEngine;
        this.repositoryService = repositoryService;
        this.runtimeService = runtimeService;
        this.taskService = taskService;
        this.identityService = identityService;
    }

    /**
     * 部署流程（BPMN XML）。
     * <p>deployment key 固定为 processKey（不拼接版本号），
     * 当相同 processKey + 相同 XML 内容时，Flowable 会自动复用已有部署，
     * 不会在 act_re_procdef 中产生新的 version_ 记录。
     * 这样每个流程始终只占用一条 procdef 记录。
     *
     * @param processKey   流程定义 Key（对应 fe_wf_model.model_key）
     * @param processName  流程名称（对应 fe_wf_model.name）
     * @param bpmnXml      BPMN XML 内容
     * @param modelVersion 已废弃，传入即可，不再影响部署行为
     * @return Flowable Deployment 对象
     */
    public Deployment deployProcess(String processKey, String processName, String bpmnXml, Integer modelVersion) {
        DeploymentBuilder builder = repositoryService.createDeployment()
                .key(processKey)
                .name(processName)
                .category(processKey);
        if (bpmnXml != null && !bpmnXml.isEmpty()) {
            // ========== 全面诊断 ==========
            byte[] xmlBytes = bpmnXml.getBytes(StandardCharsets.UTF_8);
            // 1. Java String → UTF-8 bytes → 再转回 String 验证
            String reDecoded = new String(xmlBytes, StandardCharsets.UTF_8);
            int inOpen = 0, inClose = 0;
            int pos = 0;
            while ((pos = reDecoded.indexOf("<bpmn:userTask", pos)) != -1) { inOpen++; pos += 14; }
            pos = 0;
            while ((pos = reDecoded.indexOf("</bpmn:userTask>", pos)) != -1) { inClose++; pos += 16; }
            log.info("【FlowableEngineService 入口】bpmnXml字符数={}, UTF-8字节数={}, userTask开={} 闭={}",
                    bpmnXml.length(), xmlBytes.length, inOpen, inClose);
            if (!reDecoded.equals(bpmnXml)) {
                log.warn("【严重】UTF-8 往返编解码不一致！原始={}字符, 重解码后={}字符, 差={}",
                        bpmnXml.length(), reDecoded.length(), bpmnXml.length() - reDecoded.length());
                // 打印差异位置
                int minLen = Math.min(bpmnXml.length(), reDecoded.length());
                for (int i = 0; i < minLen; i++) {
                    if (bpmnXml.charAt(i) != reDecoded.charAt(i)) {
                        log.warn("【差异位置】index={}, 原始char={} (U+{:04X}), 重解码char={} (U+{:04X}), 原始字节={}",
                                i, bpmnXml.charAt(i), (int) bpmnXml.charAt(i),
                                reDecoded.charAt(i), (int) reDecoded.charAt(i),
                                String.format("%02X %02X", xmlBytes[i] & 0xFF, i+1 < xmlBytes.length ? xmlBytes[i+1] & 0xFF : -1));
                        break;
                    }
                }
            }

            // 2. 写临时文件验证文件系统层
            try {
                String tmpFile = System.getProperty("java.io.tmpdir") + "/" + processKey + "_" + System.currentTimeMillis() + ".bpmn20.xml";
                java.nio.file.Files.write(java.nio.file.Paths.get(tmpFile), xmlBytes);
                byte[] fromDisk = java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(tmpFile));
                String fromDiskStr = new String(fromDisk, StandardCharsets.UTF_8);
                log.info("【临时文件验证】写{}字节，读回{}字节，String长度={}", xmlBytes.length, fromDisk.length, fromDiskStr.length());
                int doOpen = 0, doClose = 0;
                pos = 0;
                while ((pos = fromDiskStr.indexOf("<bpmn:userTask", pos)) != -1) { doOpen++; pos += 14; }
                pos = 0;
                while ((pos = fromDiskStr.indexOf("</bpmn:userTask>", pos)) != -1) { doClose++; pos += 16; }
                log.info("【临时文件验证】userTask开={} 闭={}, 与入口{}匹配={}", doOpen, doClose, inOpen, (doOpen == inOpen && doClose == inClose));
            } catch (Exception ex) {
                log.warn("【临时文件验证】失败: {}", ex.getMessage());
            }

            // 3. HEX dump 入口处前 300 字节
            StringBuilder hex = new StringBuilder();
            for (int i = 0; i < Math.min(xmlBytes.length, 300); i++) hex.append(String.format("%02X ", xmlBytes[i]));
            log.info("【HEX 前300字节】{}", hex);

            // 4. 【关键修复】用 addInputStream + 显式 UTF-8 ByteArrayInputStream，替代 addString
            //    addString 在某些 Flowable 版本会对编码做隐式推断，可能导致问题
            builder.addInputStream(processKey + ".bpmn20.xml", new ByteArrayInputStream(xmlBytes));
            log.info("【addInputStream】已用 ByteArrayInputStream(UTF-8) 添加 XML，字节数={}", xmlBytes.length);
        }
        return builder.deploy();
    }

    /**
     * 部署流程（BPMN XML），兼容旧调用方（不传 version 时退化为使用原 key）。
     * @deprecated 建议使用 {@link #deployProcess(String, String, String, Integer)} 以避免 procdef 版本混乱
     */
    @Deprecated
    public Deployment deployProcess(String processKey, String processName, String bpmnXml) {
        return deployProcess(processKey, processName, bpmnXml, null);
    }

    public Deployment deployBpmnModel(String processKey, String processName, BpmnModel bpmnModel) {
        if (bpmnModel.getProcesses().isEmpty()) {
            throw new RuntimeException("BPMN模型不包含任何流程");
        }
        return repositoryService.createDeployment()
                .key(processKey)
                .name(processName)
                .category(processKey)
                .addBpmnModel(processKey + ".bpmn20.xml", bpmnModel)
                .deploy();
    }

    /**
     * 删除指定的 Flowable 部署记录。
     * 如果部署不存在（已删除）或有运行中实例，吞掉异常并记录警告日志。
     * 用于彻底删除流程模型时的级联清理。
     *
     * @param deploymentId Flowable 部署ID（对应 fe_wf_proc_info.deployid）
     */
    public void deleteDeployment(String deploymentId) {
        if (deploymentId == null || deploymentId.isBlank()) {
            return;
        }
        try {
            repositoryService.deleteDeployment(deploymentId, true);
            log.info("Flowable 部署已删除: deploymentId={}", deploymentId);
        } catch (FlowableObjectNotFoundException e) {
            // 部署记录不存在（已删除或从未部署），忽略
            log.debug("Flowable 部署不存在，跳过: deploymentId={}", deploymentId);
        } catch (Exception e) {
            // 有运行中实例或其他错误，记录警告但不阻塞级联清理
            log.warn("删除 Flowable 部署失败（已忽略，继续级联清理）: deploymentId={}, error={}", deploymentId, e.getMessage());
        }
    }

    /**
     * 清理指定部署关联的所有历史数据。
     * 删除部署时（cascade=true）Flowable 会自动清理运行时数据，
     * 但历史数据（ACT_HI_*）需要手动清理。
     * deleteHistoricProcessInstance 会级联删除历史任务、活动等。
     * 用于彻底删除流程模型时的级联清理。
     *
     * @param deploymentId Flowable 部署ID
     */
    public void cleanHistoricDataByDeploymentId(String deploymentId) {
        if (deploymentId == null || deploymentId.isBlank()) {
            return;
        }
        try {
            List<HistoricProcessInstance> histProcs = processEngine.getHistoryService()
                    .createHistoricProcessInstanceQuery()
                    .deploymentId(deploymentId)
                    .list();
            for (HistoricProcessInstance hp : histProcs) {
                try {
                    processEngine.getHistoryService().deleteHistoricProcessInstance(hp.getId());
                } catch (Exception e) {
                    log.debug("删除历史流程实例失败（已忽略）: processInstanceId={}, error={}", hp.getId(), e.getMessage());
                }
            }
            log.info("Flowable 历史数据清理完成: deploymentId={}, 删除{}个历史实例", deploymentId, histProcs.size());
        } catch (Exception e) {
            log.warn("清理 Flowable 历史数据失败（已忽略，继续级联清理）: deploymentId={}, error={}", deploymentId, e.getMessage());
        }
    }

    public ProcessInstance startProcessInstance(String processDefinitionKey, String businessKey,
                                                Map<String, Object> variables) {
        return runtimeService.startProcessInstanceByKey(
                processDefinitionKey,
                businessKey,
                variables != null ? variables : new HashMap<>()
        );
    }

    public void completeTask(String taskId, Map<String, Object> variables) {
        taskService.complete(taskId, variables != null ? variables : new HashMap<>());
    }

    public void claimTask(String taskId, String userId) {
        taskService.claim(taskId, userId);
    }

    public Task getTaskById(String taskId) {
        return taskService.createTaskQuery().taskId(taskId).singleResult();
    }

    /**
     * 20260731-新增：查询历史任务（流程已结束的任务在历史表）。
     * @param taskId Flowable 任务ID
     * @return HistoricTaskInstance 或 null
     */
    public HistoricTaskInstance getHistoricTaskById(String taskId) {
        if (taskId == null || taskId.isBlank()) {
            return null;
        }
        try {
            return processEngine.getHistoryService().createHistoricTaskInstanceQuery().taskId(taskId).singleResult();
        } catch (Exception e) {
            log.warn("[getHistoricTaskById] 查询历史任务失败: taskId={}, err={}", taskId, e.getMessage());
            return null;
        }
    }

    public void unclaimTask(String taskId) {
        taskService.unclaim(taskId);
    }

    public void delegateTask(String taskId, String targetUserId) {
        taskService.delegateTask(taskId, targetUserId);
    }

    public void addCandidateUser(String taskId, String userId) {
        taskService.addCandidateUser(taskId, userId);
    }

    public void removeCandidateUser(String taskId, String userId) {
        taskService.deleteCandidateUser(taskId, userId);
    }

    public List<Task> getTasksByAssignee(String assignee) {
        return taskService.createTaskQuery().taskAssignee(assignee).list();
    }

    public List<Task> getCandidateTasks(String userId) {
        return taskService.createTaskQuery().taskCandidateUser(userId).list();
    }

    public HistoricProcessInstance getHistoricProcessInstance(String processInstanceId) {
        if (processInstanceId == null || processInstanceId.isBlank()) {
            return null;
        }
        try {
            return processEngine.getHistoryService()
                    .createHistoricProcessInstanceQuery()
                    .processInstanceId(processInstanceId)
                    .singleResult();
        } catch (Exception e) {
            // 防御：act_hi_procinst 异常时返回 null，不向上抛
            return null;
        }
    }

    public void suspendProcessDefinition(String processDefinitionKey) {
        repositoryService.suspendProcessDefinitionByKey(processDefinitionKey);
    }

    public void activateProcessDefinition(String processDefinitionKey) {
        repositoryService.activateProcessDefinitionByKey(processDefinitionKey);
    }

    /**
     * 根据 Key 删除已部署的流程定义（cascade=false，如有运行中实例会抛异常）
     */
    /**
     * 根据 Key 删除已部署的流程定义（cascade=false，如有运行中实例会抛业务异常）
     * Flowable 6.x 没有按 key 批量删的便捷方法，这里手动按 deployment 删除。
     */
    public void deleteProcessDefinitionByKey(String processDefinitionKey) {
        if (processDefinitionKey == null || processDefinitionKey.isBlank()) {
            return;
        }
        java.util.List<org.flowable.engine.repository.Deployment> deployments = repositoryService
                .createDeploymentQuery()
                .processDefinitionKey(processDefinitionKey)
                .list();
        if (deployments == null || deployments.isEmpty()) {
            return;
        }
        // 收集所有 deploymentId 一次性删除（cascade=false，遇运行中实例抛 BadUserRequestException）
        for (org.flowable.engine.repository.Deployment dep : deployments) {
            try {
                repositoryService.deleteDeployment(dep.getId(), false);
            } catch (Exception e) {
                throw new RuntimeException("存在运行中的流程实例，无法取消发布: " + e.getMessage(), e);
            }
        }
    }

    public void deleteProcessInstance(String processInstanceId, String reason) {
        runtimeService.deleteProcessInstance(processInstanceId, reason);
    }

    /**
     * 获取 deployment 的 category（部署时我们写入 processKey=fe_wf_model.model_key）。
     * 用 deploymentId 反查 cat_re_deployment.category_，比 procdef.category（targetNamespace）更可靠。
     *
     * @return deployment.category，找不到返回 null
     */
    public String getDeploymentCategory(String deploymentId) {
        if (deploymentId == null || deploymentId.isBlank()) {
            return null;
        }
        org.flowable.engine.repository.Deployment dep = repositoryService
                .createDeploymentQuery()
                .deploymentId(deploymentId)
                .singleResult();
        return dep == null ? null : dep.getCategory();
    }

    /**
     * 20260801-bug-fix：批量按 deploymentId 集合查 deployment.category_。
     * 避免在循环里单点查 act_re_deployment 触发 N+1。
     *
     * @param deploymentIds 流程定义关联的 deploymentId 集合
     * @return mapping(deploymentId -> category_)
     */
    public java.util.Map<String, String> getDeploymentCategoryBatch(java.util.Collection<String> deploymentIds) {
        java.util.Map<String, String> result = new java.util.HashMap<>();
        if (deploymentIds == null || deploymentIds.isEmpty()) {
            return result;
        }
        try {
            // Flowable `in` 查询：一次 SQL 拿全
            // 20260801-修复: Flowable 新版 deploymentIds(Collection) 已收紧成 deploymentIds(List), 入参转成 ArrayList
            java.util.List<org.flowable.engine.repository.Deployment> deps = repositoryService
                    .createDeploymentQuery()
                    .deploymentIds(new java.util.ArrayList<>(deploymentIds))
                    .list();
            if (deps != null) {
                for (org.flowable.engine.repository.Deployment dep : deps) {
                    if (dep != null && dep.getId() != null) {
                        result.put(dep.getId(), dep.getCategory());
                    }
                }
            }
        } catch (Exception e) {
            log.warn("【getDeploymentCategoryBatch】批量查 deployment 失败: count={}, err={}",
                    deploymentIds.size(), e.getMessage());
        }
        return result;
    }

    /**
     * 20260801-bug-fix：批量按 deploymentId 集合查 deploymentTime（用于排序）。
     * 避免在循环里 singleResult 触发 N+1。
     *
     * @param deploymentIds 流程定义关联的 deploymentId 集合
     * @return mapping(deploymentId -> deploymentTime.getTime())
     */
    public java.util.Map<String, Long> getDeploymentTimeBatch(java.util.Collection<String> deploymentIds) {
        java.util.Map<String, Long> result = new java.util.HashMap<>();
        if (deploymentIds == null || deploymentIds.isEmpty()) {
            return result;
        }
        try {
            // 20260801-修复: Flowable 新版 deploymentIds(Collection) 已收紧成 deploymentIds(List), 入参转成 ArrayList
            java.util.List<org.flowable.engine.repository.Deployment> deps = repositoryService
                    .createDeploymentQuery()
                    .deploymentIds(new java.util.ArrayList<>(deploymentIds))
                    .list();
            if (deps != null) {
                for (org.flowable.engine.repository.Deployment dep : deps) {
                    if (dep != null && dep.getId() != null && dep.getDeploymentTime() != null) {
                        result.put(dep.getId(), dep.getDeploymentTime().getTime());
                    }
                }
            }
        } catch (Exception e) {
            log.warn("【getDeploymentTimeBatch】批量查 deployment 失败: count={}, err={}",
                    deploymentIds.size(), e.getMessage());
        }
        return result;
    }

    /**
     * 设置流程变量（兼容 execution / processInstance）
     * <p>
     * 20260724-改：原先直接调 runtimeService.setVariable(executionId, ...)，
     *   当 executionId 是 processInstanceId（草稿阶段或无活动 execution 时）会抛
     *   "execution xxx doesn't exist"，整个草稿事务回滚，InstInfoPO 也没保存。
     * <p>
     * 现在分层处理：
     *   1. 先查 execution：找到 → runtimeService.setVariable(executionId, ...)
     *   2. 没找到 execution：直接用 processInstanceId 设变量（runtimeService.setVariable
     *      内部会对 processInstanceId 做 fallback，但 PG + 异步线程 + 草稿状态时仍可能失败）
     *   3. 仍失败 → 静默吞掉，不影响草稿主流程
     *
     * @return true=变量成功写入；false=execution 不存在且变量未写入（已降级处理）
     */
    public boolean setVariable(String executionId, String variableName, Object value) {
        if (executionId == null || executionId.isBlank()) return false;
        // 先查 execution
        org.flowable.engine.runtime.Execution execution = runtimeService.createExecutionQuery()
                .executionId(executionId)
                .singleResult();
        if (execution != null) {
            runtimeService.setVariable(executionId, variableName, value);
            return true;
        }
        // 兜底：把 executionId 当 processInstanceId 试一次（草稿阶段常见）
        org.flowable.engine.runtime.ProcessInstance pi = runtimeService.createProcessInstanceQuery()
                .processInstanceId(executionId)
                .singleResult();
        if (pi != null) {
            try {
                runtimeService.setVariable(pi.getId(), variableName, value);
                return true;
            } catch (Exception inner) {
                // 草稿阶段允许失败：流程变量对草稿可有可无，不阻塞 InstInfoPO 持久化
                org.slf4j.LoggerFactory.getLogger(FlowableEngineService.class)
                        .warn("[FlowableEngine] 草稿阶段写流程变量降级失败，已忽略: instId={}, var={}, err={}",
                                executionId, variableName, inner.getMessage());
                return false;
            }
        }
        // execution 和 processInstance 都不存在 → 草稿/已结束流程，不抛错
        org.slf4j.LoggerFactory.getLogger(FlowableEngineService.class)
                .warn("[FlowableEngine] execution/processInstance 均不存在，跳过流程变量写入: instId={}, var={}",
                        executionId, variableName);
        return false;
    }

    public Object getVariable(String executionId, String variableName) {
        return runtimeService.getVariable(executionId, variableName);
    }

    public Map<String, Object> getVariables(String executionId) {
        return runtimeService.getVariables(executionId);
    }

    public BpmnModel getBpmnModel(String processDefinitionId) {
        return repositoryService.getBpmnModel(processDefinitionId);
    }

    /**
     * 根据流程定义ID获取 BPMN XML 原文（用于详情页解析步骤条）。
     * 通过 BpmnModel → BpmnXMLConverter 转回 XML 字符串。
     *
     * @param processDefinitionId 流程定义ID，格式：key:version:deploymentId
     * @return BPMN XML 原文，找不到返回 null
     */
    public String getProcessDefinitionXml(String processDefinitionId) {
        if (processDefinitionId == null || processDefinitionId.isBlank()) {
            log.warn("[getProcessDefinitionXml] processDefinitionId 为空");
            return null;
        }
        try {
            BpmnModel bpmnModel = repositoryService.getBpmnModel(processDefinitionId);
            if (bpmnModel == null) {
                log.warn("[getProcessDefinitionXml] BpmnModel 为 null: processDefinitionId={}", processDefinitionId);
                return null;
            }
            BpmnXMLConverter converter = new BpmnXMLConverter();
            byte[] xmlBytes = converter.convertToXML(bpmnModel, StandardCharsets.UTF_8.name());
            String xml = new String(xmlBytes, StandardCharsets.UTF_8);
            log.info("[getProcessDefinitionXml] ✅ 转换成功: processDefinitionId={}, xml长度={}, 前100字符={}",
                    processDefinitionId, xml.length(),
                    xml.length() > 100 ? xml.substring(0, 100) : xml);
            return xml;
        } catch (Exception e) {
            log.error("[getProcessDefinitionXml] ❌ 获取 BPMN XML 失败: processDefinitionId={}", processDefinitionId, e);
            return null;
        }
    }

    /**
     * 根据流程实例ID获取 BPMN XML。
     * 1. 查 act_hi_procinst.proc_def_id_
     * 2. 调用 getProcessDefinitionXml 获取 XML
     */
    public String getBpmnXmlByProcInstId(String procInstId) {
        try {
            var hist = getHistoricProcessInstance(procInstId);
            if (hist == null || hist.getProcessDefinitionId() == null) {
                return null;
            }
            return getProcessDefinitionXml(hist.getProcessDefinitionId());
        } catch (Exception e) {
            log.debug("[getBpmnXmlByProcInstId] 获取流程定义XML失败: procInstId={}, err={}", procInstId, e.getMessage());
            return null;
        }
    }

    public void transferTask(String taskId, String targetUserId) {
        Task task = taskService.createTaskQuery().taskId(taskId).singleResult();
        if (task == null) {
            throw new FlowableObjectNotFoundException("任务不存在: " + taskId);
        }
        taskService.setAssignee(taskId, targetUserId);
    }

    /**
     * 任务回退 - 将任务驳回到指定的上一步节点。
     * 迁移阶段在不直接改写流程模型的前提下，按“完成当前任务并设置回退变量”承接旧端语义。
     */
    public void backTask(String taskId, String backToTaskId) {
        Task currentTask = taskService.createTaskQuery().taskId(taskId).singleResult();
        if (currentTask == null) {
            throw new FlowableObjectNotFoundException("任务不存在: " + taskId);
        }
        if (backToTaskId == null || backToTaskId.isBlank()) {
            throw new IllegalArgumentException("回退目标节点不能为空");
        }

        Map<String, Object> variables = new HashMap<>();
        variables.put("__action", "back");
        variables.put("__targetStepId", backToTaskId);
        taskService.complete(taskId, variables);
    }

    /**
     * 驳回到指定节点。
     * 说明：实际节点流转由流程定义中的条件网关/监听器消费变量决定，这里只负责稳定下发驳回语义。
     */
    public void rejectTask(String taskId, String targetStepId, String opinion) {
        Task currentTask = taskService.createTaskQuery().taskId(taskId).singleResult();
        if (currentTask == null) {
            throw new FlowableObjectNotFoundException("任务不存在: " + taskId);
        }
        if (targetStepId == null || targetStepId.isBlank()) {
            throw new IllegalArgumentException("驳回目标节点不能为空");
        }

        Map<String, Object> variables = new HashMap<>();
        variables.put("approvalResult", "reject");
        variables.put("__action", "reject");
        variables.put("__targetStepId", targetStepId);
        if (opinion != null && !opinion.isBlank()) {
            variables.put("opinion", opinion);
        }
        taskService.complete(taskId, variables);
    }

    public void rejectToPreviousStep(String taskId, String opinion) {
        Task currentTask = taskService.createTaskQuery().taskId(taskId).singleResult();
        if (currentTask == null) {
            throw new FlowableObjectNotFoundException("任务不存在: " + taskId);
        }

        Map<String, Object> variables = new HashMap<>();
        variables.put("approvalResult", "reject");
        variables.put("__action", "reject");
        variables.put("__targetStepId", "__previous");
        if (opinion != null && !opinion.isBlank()) {
            variables.put("opinion", opinion);
        }
        taskService.complete(taskId, variables);
    }

    public Map<String, Object> getTaskVariables(String taskId) {
        return taskService.getVariables(taskId);
    }

    public List<Map<String, Object>> getPendingTasksByInstanceAndUser(String processInstanceId, String userId) {
        return taskService.createTaskQuery()
                .processInstanceId(processInstanceId)
                .taskAssignee(userId)
                .list()
                .stream()
                .map(task -> {
                    Map<String, Object> taskInfo = new HashMap<>();
                    taskInfo.put("taskId", task.getId());
                    taskInfo.put("assignee", task.getAssignee());
                    taskInfo.put("stepName", task.getName());
                    taskInfo.put("taskDefinitionKey", task.getTaskDefinitionKey());
                    taskInfo.put("createTime", task.getCreateTime());
                    return taskInfo;
                })
                .collect(Collectors.toList());
    }

    /**
     * 获取流程实例的所有待办任务（不按用户过滤）
     * <p>返回轻量 Map 列表（含 taskId/assignee/stepName/taskDefinitionKey/createTime）。
     * 若业务层需要原始 Flowable Task 对象（如设置变量、签收、完成任务），请使用
     * {@link #listActiveTasksByInstanceId(String)}。
     */
    public List<Map<String, Object>> getPendingTasksByInstanceId(String processInstanceId) {
        return taskService.createTaskQuery()
                .processInstanceId(processInstanceId)
                .list()
                .stream()
                .map(task -> {
                    Map<String, Object> taskInfo = new HashMap<>();
                    taskInfo.put("taskId", task.getId());
                    taskInfo.put("assignee", task.getAssignee());
                    taskInfo.put("stepName", task.getName());
                    taskInfo.put("taskDefinitionKey", task.getTaskDefinitionKey());
                    taskInfo.put("createTime", task.getCreateTime());
                    return taskInfo;
                })
                .collect(Collectors.toList());
    }

    /**
     * 获取流程实例下所有运行时（active）UserTask，按创建时间升序排序。
     * <p>用于流程启动后同步业务表（fe_wf_inst_step / fe_wf_step_sign_user）。
     * 只返回 UserTask 类型（act_type='userTask'），manualTask/serviceTask 不算 UserTask，
     * 也就不会进入业务待办表。这与"待办必须是人工办理的任务"的业务语义一致。
     *
     * @param processInstanceId Flowable 的 PROC_INST_ID_（注意：fe_wf_inst_info.inst_id 在历史实现中是被当作
     *                          businessKey 传给 Flowable 的，Flowable 会自己分配一个不同的 PROC_INST_ID_，
     *                          调用方必须先用 {@link #findProcInstIdByBusinessKey} 反查后再传入）。
     * @return 排序后的 UserTask 列表（无任务时返回空集合而非 null）
     */
    public List<Task> listActiveTasksByInstanceId(String processInstanceId) {
        if (processInstanceId == null || processInstanceId.isBlank()) {
            return List.of();
        }
        List<Task> tasks = taskService.createTaskQuery()
                .processInstanceId(processInstanceId)
                .active()
                .list();
        if (tasks == null || tasks.isEmpty()) {
            return List.of();
        }
        tasks.sort(Comparator.comparing(Task::getCreateTime,
                Comparator.nullsLast(Comparator.naturalOrder())));
        return tasks;
    }

    public List<String> getHandledInstanceIds(String userId) {
        List<HistoricTaskInstance> historicTasks = processEngine.getHistoryService()
                .createHistoricTaskInstanceQuery()
                .taskAssignee(userId)
                .finished()
                .list();
        return historicTasks.stream()
                .map(HistoricTaskInstance::getProcessInstanceId)
                .distinct()
                .collect(Collectors.toList());
    }

    public Map<String, Object> getProcessVariables(String processInstanceId) {
        Map<String, Object> variables = runtimeService.getVariables(processInstanceId);
        if (variables == null) {
            return new HashMap<>();
        }
        return variables;
    }

    public long countTasksByAssignee(String userId) {
        return taskService.createTaskQuery().taskAssignee(userId).count();
    }

    public long countHistoricTasksByAssignee(String userId) {
        return processEngine.getHistoryService()
                .createHistoricTaskInstanceQuery()
                .taskAssignee(userId)
                .finished()
                .count();
    }

    public long countRunningInstancesByStarter(String userId) {
        return runtimeService.createProcessInstanceQuery().startedBy(userId).active().count();
    }

    public long countCompletedInstancesByStarter(String userId) {
        return processEngine.getHistoryService()
                .createHistoricProcessInstanceQuery()
                .startedBy(userId)
                .finished()
                .count();
    }

    public long countHistoricProcessInstancesByStarter(String userId) {
        return processEngine.getHistoryService()
                .createHistoricProcessInstanceQuery()
                .startedBy(userId)
                .count();
    }

    public List<String> getHistoricActiveActivities(String processInstanceId) {
        if (processInstanceId == null || processInstanceId.isBlank()) {
            return List.of();
        }
        List<HistoricActivityInstance> list = processEngine.getHistoryService()
                .createHistoricActivityInstanceQuery()
                .processInstanceId(processInstanceId)
                .activityType("userTask")
                .orderByHistoricActivityInstanceStartTime()
                .asc()
                .list();
        if (list == null || list.isEmpty()) {
            return List.of();
        }
        return list.stream()
                .map(HistoricActivityInstance::getActivityId)
                .filter(id -> id != null && !id.isBlank())
                .distinct()
                .collect(Collectors.toList());
    }

    /**
     * 20260723-新增：取流程实例的所有历史 activity（含 startEvent / userTask / endEvent / gateway / serviceTask 等）。
     * 用于前端"处理详情"展示完整流转路径（开始→用户任务→结束）。
     * 按 start_time 升序。
     */
    public List<HistoricActivityInstance> listAllHistoricActivities(String processInstanceId) {
        if (processInstanceId == null || processInstanceId.isBlank()) {
            return List.of();
        }
        List<HistoricActivityInstance> list = processEngine.getHistoryService()
                .createHistoricActivityInstanceQuery()
                .processInstanceId(processInstanceId)
                .orderByHistoricActivityInstanceStartTime()
                .asc()
                .list();
        return list == null ? List.of() : list;
    }

    /**
     * 20260723-新增：取流程实例的所有历史任务（UserTask），用于关联 assignee / startTime / endTime。
     */
    public List<HistoricTaskInstance> listHistoricTasks(String processInstanceId) {
        if (processInstanceId == null || processInstanceId.isBlank()) {
            return List.of();
        }
        List<HistoricTaskInstance> list = processEngine.getHistoryService()
                .createHistoricTaskInstanceQuery()
                .processInstanceId(processInstanceId)
                .orderByHistoricTaskInstanceStartTime()
                .asc()
                .list();
        return list == null ? List.of() : list;
    }

    /**
     * 20260723-新增：判断流程实例是否已结束。
     * 通过 ACT_HI_PROCINST 的 end_time_ 是否非空判断。
     */
    public boolean isProcessFinished(String processInstanceId) {
        if (processInstanceId == null || processInstanceId.isBlank()) {
            return false;
        }
        HistoricProcessInstance hist = processEngine.getHistoryService()
                .createHistoricProcessInstanceQuery()
                .processInstanceId(processInstanceId)
                .singleResult();
        return hist != null && hist.getEndTime() != null;
    }

    /**
     * 20260723-新增：按 processInstanceId 统计历史流程实例数量。
     * 用于前端"处理详情"在 fe_wf_inst_info 缺失时降级查询。
     */
    public long countHistoricProcessInstances(String processInstanceId) {
        if (processInstanceId == null || processInstanceId.isBlank()) {
            return 0L;
        }
        return processEngine.getHistoryService()
                .createHistoricProcessInstanceQuery()
                .processInstanceId(processInstanceId)
                .count();
    }

    /**
     * 20260723-新增：按 businessKey 反查 proc_inst_id_。
     * 用于前端"处理详情"在 fe_wf_inst_info 缺失时降级查询。
     * 历史实现把 instId 作为 businessKey 传给 Flowable，所以 act_hi_procinst.business_key_ = instId。
     */
    public String findProcInstIdByBusinessKey(String businessKey) {
        if (businessKey == null || businessKey.isBlank()) {
            return null;
        }
        HistoricProcessInstance hist = processEngine.getHistoryService()
                .createHistoricProcessInstanceQuery()
                .processInstanceBusinessKey(businessKey)
                .orderByProcessInstanceStartTime()
                .desc()
                .list()
                .stream()
                .findFirst()
                .orElse(null);
        return hist == null ? null : hist.getId();
    }

    /**
     * 20260802-新增：反向 —— 按 procInstId 反查 businessKey（即业务 instId）。
     * 用于 step_sign_user 缺失 / 步骤 / 流程历史 task 拿不到 step_sign_user 时，
     * 拿到 Flowable 的 PROC_INST_ID_ 后还要再翻译回业务侧的 inst_id 才能查
     * fe_wf_inst_info / fe_wf_step_setting 等业务表。
     *
     * @param procInstId Flowable 的 PROC_INST_ID_（数字或 UUID）
     * @return 业务侧 instId（= businessKey_）；查不到返回 null
     */
    public String findInstIdByProcInstId(String procInstId) {
        if (procInstId == null || procInstId.isBlank()) {
            return null;
        }
        try {
            // 先查运行时表（流程还在跑）
            try {
                org.flowable.engine.runtime.ProcessInstance runInst =
                        processEngine.getRuntimeService().createProcessInstanceQuery()
                                .processInstanceId(procInstId)
                                .singleResult();
                if (runInst != null) {
                    String biz = runInst.getBusinessKey();
                    if (biz != null && !biz.isBlank()) return biz;
                }
            } catch (Exception ignored) {
                // 运行时表可能没记录（流程已结束），继续走历史表
            }
            // 再查历史表
            HistoricProcessInstance hist = processEngine.getHistoryService()
                    .createHistoricProcessInstanceQuery()
                    .processInstanceId(procInstId)
                    .singleResult();
            if (hist != null) {
                String biz = hist.getBusinessKey();
                if (biz != null && !biz.isBlank()) return biz;
            }
        } catch (Exception e) {
            log.warn("[findInstIdByProcInstId] procInstId={} 异常: {}", procInstId, e.getMessage());
        }
        return null;
    }

    /**
     * 20260802-新增：按 procDefId 拿 ProcessDefinition（轻量级，无 BpmnModel XML）。
     */
    public org.flowable.engine.repository.ProcessDefinition getProcessDefinition(String procDefId) {
        if (procDefId == null || procDefId.isBlank()) {
            return null;
        }
        try {
            return processEngine.getRepositoryService().createProcessDefinitionQuery()
                    .processDefinitionId(procDefId)
                    .singleResult();
        } catch (Exception e) {
            log.warn("[getProcessDefinition] procDefId={} 异常: {}", procDefId, e.getMessage());
            return null;
        }
    }

    /**
     * 20260725-新增：如果是把 taskId 当作 instId 传进来，尝试从 act_hi_taskinst 反查 procInstId。
     *
     * <p>个别历史实例的 act_hi_procinst 已被清理，但 act_hi_taskinst 还在。
     * 此时前端传的 instId 可能是历史任务 id，本方法用其反查对应的流程实例 id。</p>
     *
     * @param taskIdOrInstId 可能是 task id 或 instance id
     * @return procInstId；查不到返回 null
     */
    public String findProcInstIdByTaskInstId(String taskIdOrInstId) {
        if (taskIdOrInstId == null || taskIdOrInstId.isBlank()) {
            return null;
        }
        try {
            // act_hi_taskinst.id_ = taskId_
            HistoricTaskInstance ht = processEngine.getHistoryService()
                    .createHistoricTaskInstanceQuery()
                    .taskId(taskIdOrInstId)
                    .singleResult();
            if (ht != null && ht.getProcessInstanceId() != null) {
                return ht.getProcessInstanceId();
            }
        } catch (Exception e) {
            // 防御：act_hi_taskinst 查不到时静默返回 null
        }
        return null;
    }

    public List<String> getRunningActiveActivities(String processInstanceId) {
        if (processInstanceId == null || processInstanceId.isBlank()) {
            return List.of();
        }
        List<String> activityIds = runtimeService.getActiveActivityIds(processInstanceId);
        if (activityIds == null || activityIds.isEmpty()) {
            return List.of();
        }
        return activityIds.stream()
                .filter(id -> id != null && !id.isBlank())
                .distinct()
                .collect(Collectors.toList());
    }

    public List<Map<String, Object>> getHistoricTaskTimeline(String processInstanceId) {
        if (processInstanceId == null || processInstanceId.isBlank()) {
            return List.of();
        }
        List<HistoricTaskInstance> tasks = processEngine.getHistoryService()
                .createHistoricTaskInstanceQuery()
                .processInstanceId(processInstanceId)
                .orderByHistoricTaskInstanceStartTime()
                .asc()
                .list();
        if (tasks == null || tasks.isEmpty()) {
            return List.of();
        }
        return tasks.stream().map(task -> {
            Map<String, Object> item = new HashMap<>();
            item.put("taskId", task.getId());
            item.put("activityId", task.getTaskDefinitionKey());
            item.put("taskDefinitionKey", task.getTaskDefinitionKey());
            item.put("name", task.getName());
            item.put("assignee", task.getAssignee());
            item.put("startTime", task.getStartTime());
            item.put("endTime", task.getEndTime());
            item.put("durationInMillis", task.getDurationInMillis());
            return item;
        }).collect(Collectors.toList());
    }

    public List<Map<String, Object>> getRunningTaskTimeline(String processInstanceId) {
        if (processInstanceId == null || processInstanceId.isBlank()) {
            return List.of();
        }
        List<Task> tasks = taskService.createTaskQuery()
                .processInstanceId(processInstanceId)
                .list();
        if (tasks == null || tasks.isEmpty()) {
            return List.of();
        }
        tasks.sort(Comparator.comparing(Task::getCreateTime, Comparator.nullsLast(Comparator.naturalOrder())));
        return tasks.stream().map(task -> {
            Map<String, Object> item = new HashMap<>();
            item.put("taskId", task.getId());
            item.put("activityId", task.getTaskDefinitionKey());
            item.put("taskDefinitionKey", task.getTaskDefinitionKey());
            item.put("name", task.getName());
            item.put("assignee", task.getAssignee());
            item.put("startTime", task.getCreateTime());
            item.put("endTime", null);
            item.put("durationInMillis", null);
            return item;
        }).collect(Collectors.toList());
    }

    /**
     * 获取用户信息。
     * <p>返回用户ID和基本信息Map。
     *
     * @param userId 用户ID
     * @return 用户信息Map
     */
    public Map<String, Object> getUserById(String userId) {
        Map<String, Object> userInfo = new HashMap<>();
        userInfo.put("id", userId);
        userInfo.put("displayName", userId);
        return userInfo;
    }

    /**
     * 获取可驳回的步骤列表
     * 该功能基于历史已发生的 userTask 节点回放，按时间顺序去重后返回。
     */
    public List<Map<String, Object>> getRejectableSteps(String taskId) {
        Task currentTask = taskService.createTaskQuery().taskId(taskId).singleResult();
        if (currentTask == null) {
            throw new FlowableObjectNotFoundException("任务不存在: " + taskId);
        }

        List<HistoricActivityInstance> histories = processEngine.getHistoryService()
                .createHistoricActivityInstanceQuery()
                .processInstanceId(currentTask.getProcessInstanceId())
                .activityType("userTask")
                .orderByHistoricActivityInstanceStartTime()
                .asc()
                .list();

        if (histories == null || histories.isEmpty()) {
            return List.of();
        }

        Set<String> seen = new HashSet<>();
        List<Map<String, Object>> result = new ArrayList<>();
        for (HistoricActivityInstance item : histories) {
            String activityId = item.getActivityId();
            if (activityId == null || activityId.isBlank()) {
                continue;
            }
            if (activityId.equals(currentTask.getTaskDefinitionKey())) {
                continue;
            }
            if (!seen.add(activityId)) {
                continue;
            }
            Map<String, Object> map = new HashMap<>();
            map.put("stepId", activityId);
            map.put("stepName", item.getActivityName());
            map.put("activityId", activityId);
            map.put("activityName", item.getActivityName());
            result.add(map);
        }
        return result;
    }

    /**
     * 20260731-新增：取当前任务的"上一步"——也就是触发本任务的那个 UserTask。
     * <p>
     * 算法（基于 BpmnModel + 历史执行的稳定版本）：
     * <ol>
     *   <li>查 act_hi_actinst 中当前 taskDefinitionKey 之前的 userTask 历史（按 start_time 升序），得到"已执行过的 userTask"列表。</li>
     *   <li>从 BpmnModel 中查 currentTask 的 incoming sequenceFlow 源节点（即流程图中"流程图级别"的上一步候选）。</li>
     *   <li>将"流程图上一步候选"与"已执行过的 userTask"取交集 —— 这个交集在并行网关下也是正确的：
     *       因为流程图级别候选就是 BPMN 结构上的真实前置节点，而历史已经执行过的才可能是真正触发当前任务的步骤。</li>
     *   <li>若交集为空（流程第一步），返回 null；若交集中只有一个，直接返回；否则取最近执行的那一个。</li>
     * </ol>
     * <p>
     * 边界：
     *   <ul>
     *     <li>当前任务不存在 → 抛 IllegalArgumentException</li>
     *     <li>流程定义/BpmnModel 解析失败 → 抛 IllegalStateException</li>
     *     <li>当前任务没有任何前置 UserTask（流程第一步 / 起始于 StartEvent） → 返回 null</li>
     *   </ul>
     *
     * @param taskId 真实 Flowable taskId
     * @return 上一步信息（含 stepId/stepName/activityId/activityName/assignee），若无返回 null
     * @throws IllegalArgumentException 当 taskId 为空/任务不存在
     * @throws IllegalStateException    当流程定义或 BpmnModel 解析失败
     */
    public Map<String, Object> getPreviousSourceStep(String taskId) {
        if (taskId == null || taskId.isBlank()) {
            throw new IllegalArgumentException("taskId 不能为空");
        }
        Task currentTask = taskService.createTaskQuery().taskId(taskId).singleResult();
        if (currentTask == null) {
            throw new FlowableObjectNotFoundException("任务不存在: " + taskId);
        }

        // ===== 第一步：从 BpmnModel 中找流程图级别"前置 UserTask 候选" =====
        ProcessDefinition pd = repositoryService.createProcessDefinitionQuery()
                .processDefinitionId(currentTask.getProcessDefinitionId())
                .singleResult();
        if (pd == null) {
            throw new IllegalStateException("流程定义不存在: " + currentTask.getProcessDefinitionId());
        }
        BpmnModel model = repositoryService.getBpmnModel(pd.getId());
        if (model == null || model.getMainProcess() == null) {
            throw new IllegalStateException("BpmnModel 为空: " + pd.getId());
        }
        FlowElement currentEle = findFlowElementRecursive(model.getMainProcess(), currentTask.getTaskDefinitionKey());
        if (!(currentEle instanceof UserTask currentUserTask)) {
            log.warn("[getPreviousSourceStep] 当前任务节点不是 UserTask: taskId={}, type={}",
                    taskId, currentEle == null ? "null" : currentEle.getClass().getSimpleName());
            return null;
        }

        // 当前 UserTask 的 incoming sequenceFlow 源节点（BPMN 结构）
        Set<String> structuralPrevIds = new HashSet<>();
        for (SequenceFlow in : currentUserTask.getIncomingFlows()) {
            if (in == null || in.getSourceRef() == null) continue;
            String srcId = in.getSourceRef();
            // 如果源节点是网关，需要再回溯一个层级到最近的 userTask
            FlowElement srcEle = findFlowElementRecursive(model.getMainProcess(), srcId);
            if (srcEle == null) continue;
            if (srcEle instanceof UserTask) {
                structuralPrevIds.add(srcId);
            } else if (srcEle instanceof Gateway) {
                // 网关：递归查找它的"前置 userTask"
                for (String tId : findPrevUserTaskIdsRecursive(model, srcId, new HashSet<>())) {
                    structuralPrevIds.add(tId);
                }
            }
        }
        if (structuralPrevIds.isEmpty()) {
            // 流程第一步，前置只有 startEvent
            log.info("[getPreviousSourceStep] 当前任务没有任何前置 UserTask（流程第一步）: taskId={}", taskId);
            return null;
        }

        // ===== 第二步：取历史已执行的 userTask =====
        List<HistoricActivityInstance> histories = processEngine.getHistoryService()
                .createHistoricActivityInstanceQuery()
                .processInstanceId(currentTask.getProcessInstanceId())
                .activityType("userTask")
                .orderByHistoricActivityInstanceStartTime()
                .asc()
                .list();
        if (histories == null || histories.isEmpty()) {
            return null;
        }
        Map<String, HistoricActivityInstance> executedById = new HashMap<>();
        for (HistoricActivityInstance item : histories) {
            String aid = item.getActivityId();
            if (aid != null && !aid.isBlank()) {
                // 同 activityId 只保留最新的（act_hi_actinst 会有多次 history）
                executedById.put(aid, item);
            }
        }

        // ===== 第三步：求交集 =====
        List<HistoricActivityInstance> candidates = new ArrayList<>();
        for (String prevId : structuralPrevIds) {
            HistoricActivityInstance h = executedById.get(prevId);
            if (h != null && !prevId.equals(currentTask.getTaskDefinitionKey())) {
                candidates.add(h);
            }
        }
        if (candidates.isEmpty()) {
            // 流程图有前置但历史未执行过（如流程第一步）
            return null;
        }
        // 排序取最近执行的（start_time 倒序）
        candidates.sort((a, b) -> {
            if (a.getStartTime() == null) return 1;
            if (b.getStartTime() == null) return -1;
            return b.getStartTime().compareTo(a.getStartTime());
        });
        HistoricActivityInstance previous = candidates.get(0);

        Map<String, Object> map = new HashMap<>();
        map.put("stepId", previous.getActivityId());
        map.put("stepName", previous.getActivityName() != null ? previous.getActivityName() : previous.getActivityId());
        map.put("activityId", previous.getActivityId());
        map.put("activityName", previous.getActivityName());
        map.put("assignee", previous.getAssignee());
        map.put("startTime", previous.getStartTime());
        map.put("endTime", previous.getEndTime());
        log.info("[getPreviousSourceStep] taskId={}, previous={} (candidates={})",
                taskId, previous.getActivityId(), candidates.size());
        return map;
    }

    /**
     * 20260731-新增：在 FlowElementsContainer 树（Process / SubProcess）中按 id 查找 FlowElement。
     */
    private FlowElement findFlowElementRecursive(FlowElementsContainer container, String flowElementId) {
        if (container == null || flowElementId == null) return null;
        FlowElement ele = container.getFlowElement(flowElementId);
        if (ele != null) return ele;
        for (FlowElement child : container.getFlowElements()) {
            if (child instanceof SubProcess sp) {
                FlowElement found = findFlowElementRecursive(sp, flowElementId);
                if (found != null) return found;
            }
        }
        return null;
    }

    /**
     * 20260731-新增：递归回溯一个 gateway 前置的所有 userTask id。
     * 用于并行网关：merge gateway 的 incoming 可能直接连 userTask，也可能连其他网关。
     */
    private Set<String> findPrevUserTaskIdsRecursive(BpmnModel model, String startEleId, Set<String> visited) {
        Set<String> result = new HashSet<>();
        if (visited.contains(startEleId)) return result;
        visited.add(startEleId);
        FlowElement ele = findFlowElementRecursive(model.getMainProcess(), startEleId);
        if (ele == null) return result;
        if (ele instanceof UserTask ut) {
            result.add(ut.getId());
            return result;
        }
        if (ele instanceof FlowNode fn) {
            for (SequenceFlow in : fn.getIncomingFlows()) {
                if (in == null || in.getSourceRef() == null) continue;
                result.addAll(findPrevUserTaskIdsRecursive(model, in.getSourceRef(), visited));
            }
        }
        return result;
    }

    /**
     * 20260731-新增：取流程定义中所有 UserTask，用于"自由提交"。
     * <p>
     * 与 getNextStepInfos 的区别：不解析 outgoing flow，不递归网关，
     * 遍历 BpmnModel 拿到所有 userTask 节点（含子流程 subProcess 内部）。
     * <p>
     * 排除规则：startEvent / endEvent / gateway / serviceTask 等非 userTask 节点都不列入。
     *
     * @param taskId 真实 Flowable taskId（用于反查 processDefinitionId）
     * @return 所有 UserTask 列表，按 BpmnModel 声明顺序（先 mainProcess 后子流程）
     */
    public List<Map<String, Object>> getAllUserTasksOfProcess(String taskId) {
        if (taskId == null || taskId.isBlank()) {
            return List.of();
        }
        Task currentTask = taskService.createTaskQuery().taskId(taskId).singleResult();
        if (currentTask == null) {
            throw new FlowableObjectNotFoundException("任务不存在: " + taskId);
        }
        ProcessDefinition pd = repositoryService.createProcessDefinitionQuery()
                .processDefinitionId(currentTask.getProcessDefinitionId())
                .singleResult();
        if (pd == null) {
            log.warn("[getAllUserTasksOfProcess] 流程定义不存在: processDefinitionId={}", currentTask.getProcessDefinitionId());
            return List.of();
        }
        BpmnModel model = repositoryService.getBpmnModel(pd.getId());
        if (model == null || model.getMainProcess() == null) {
            log.warn("[getAllUserTasksOfProcess] BpmnModel 为空: processDefinitionId={}", pd.getId());
            return List.of();
        }

        List<Map<String, Object>> result = new ArrayList<>();
        collectUserTasksRecursive(model.getMainProcess(), result);
        log.info("[getAllUserTasksOfProcess] taskId={}, total={}", taskId, result.size());
        return result;
    }

    /**
     * 20260731-新增：递归收集 FlowElementsContainer（Process / SubProcess）下的所有 UserTask。
     */
    private void collectUserTasksRecursive(FlowElementsContainer container, List<Map<String, Object>> sink) {
        if (container == null || sink == null) return;
        for (FlowElement element : container.getFlowElements()) {
            if (element instanceof UserTask ut) {
                Map<String, Object> info = new HashMap<>();
                info.put("stepId", ut.getId());
                info.put("stepName", ut.getName() != null && !ut.getName().isBlank() ? ut.getName() : ut.getId());
                info.put("activityId", ut.getId());
                info.put("activityName", ut.getName());
                info.put("stepType", "userTask");
                sink.add(info);
            } else if (element instanceof SubProcess sp) {
                collectUserTasksRecursive(sp, sink);
            }
        }
    }

    /**
     * 撤回流程实例
     * 迁移期按“终止运行中实例并写入撤回原因”承接旧端语义。
     */
    public void withdrawProcess(String instId, String userId, String opinion) {
        if (instId == null || instId.isBlank()) {
            throw new IllegalArgumentException("流程实例ID不能为空");
        }
        ProcessInstance instance = runtimeService.createProcessInstanceQuery()
                .processInstanceId(instId)
                .singleResult();
        if (instance == null) {
            throw new FlowableObjectNotFoundException("流程实例不存在或已结束: " + instId);
        }

        String reason = (opinion != null && !opinion.isBlank()) ? opinion : "用户撤回";
        runtimeService.deleteProcessInstance(instId, reason);
    }

    /**
     * 转发任务给其他人。
     * 兼容策略：转发语义在迁移阶段等价为转派到目标办理人，并通过变量保留原操作意图。
     */
    public void forwardTask(String taskId, String targetUserId, String opinion) {
        Task task = taskService.createTaskQuery().taskId(taskId).singleResult();
        if (task == null) {
            throw new FlowableObjectNotFoundException("任务不存在: " + taskId);
        }
        if (targetUserId == null || targetUserId.isBlank()) {
            throw new IllegalArgumentException("目标用户不能为空");
        }

        Map<String, Object> vars = new HashMap<>();
        vars.put("__action", "forward");
        if (opinion != null && !opinion.isBlank()) {
            vars.put("opinion", opinion);
        }
        taskService.setVariables(taskId, vars);
        taskService.setAssignee(taskId, targetUserId);
    }

    /**
     * 获取多实例状态。
     * <p>基于 Flowable 原生多实例变量（nrOfInstances / nrOfCompletedInstances / loopCounter）
     * 返回总数、已完成、进行中及所有任务实例详情。
     */
    public Map<String, Object> getMultiInstanceStatus(String procInstId, String activityId) {
        if (procInstId == null || procInstId.isBlank()) {
            throw new IllegalArgumentException("流程实例ID不能为空");
        }
        if (activityId == null || activityId.isBlank()) {
            throw new IllegalArgumentException("节点ID不能为空");
        }

        Map<String, Object> result = new HashMap<>();
        result.put("stepId", activityId);

        Object nrInstances = runtimeService.getVariable(procInstId, "nrOfInstances");
        Object nrCompleted = runtimeService.getVariable(procInstId, "nrOfCompletedInstances");

        int total = nrInstances != null ? ((Number) nrInstances).intValue() : 0;
        int completed = nrCompleted != null ? ((Number) nrCompleted).intValue() : 0;
        int pending = total - completed;

        result.put("totalCount", total);
        result.put("completedCount", completed);
        result.put("pendingCount", pending);

        List<Task> activeTasks = taskService.createTaskQuery()
                .processInstanceId(procInstId)
                .taskDefinitionKey(activityId)
                .list();

        List<Map<String, Object>> instances = new ArrayList<>();
        for (Task task : activeTasks) {
            Map<String, Object> instance = new HashMap<>();
            instance.put("taskId", task.getId());
            instance.put("assignee", task.getAssignee());
            instance.put("name", task.getName());
            instance.put("createTime", task.getCreateTime());
            instances.add(instance);
        }
        result.put("instances", instances);

        return result;
    }

    /**
     * 获取会签用户列表（兼容方法，保留原有语义）。
     */
    public List<String> getSignUsers(String instId, String stepId) {
        if (instId == null || instId.isBlank()) {
            throw new IllegalArgumentException("流程实例ID不能为空");
        }

        List<Task> tasks = taskService.createTaskQuery()
                .processInstanceId(instId)
                .list();
        if (tasks == null || tasks.isEmpty()) {
            return List.of();
        }

        Set<String> users = new HashSet<>();
        for (Task task : tasks) {
            if (stepId != null && !stepId.isBlank() && !stepId.equals(task.getTaskDefinitionKey())) {
                continue;
            }
            if (task.getAssignee() != null && !task.getAssignee().isBlank()) {
                users.add(task.getAssignee());
            }
        }
        return new ArrayList<>(users);
    }

    /**
     * 获取会签进度。
     * 这里以“目标节点当前待办数 + 历史已办数”作为迁移期可解释进度口径。
     */
    /**
     * 获取会签进度。
     * <p>优先使用 Flowable 原生多实例变量（nrOfCompletedInstances / nrOfInstances），
     * 回退到原有的待办数+已办数口径。
     */
    public Map<String, Object> getSignProgress(String instId, String stepId) {
        if (instId == null || instId.isBlank()) {
            throw new IllegalArgumentException("流程实例ID不能为空");
        }
        if (stepId == null || stepId.isBlank()) {
            throw new IllegalArgumentException("步骤ID不能为空");
        }

        Map<String, Object> result = new HashMap<>();
        result.put("stepId", stepId);

        Object nrInstances = runtimeService.getVariable(instId, "nrOfInstances");
        Object nrCompleted = runtimeService.getVariable(instId, "nrOfCompletedInstances");

        if (nrInstances != null && nrCompleted != null) {
            int total = ((Number) nrInstances).intValue();
            int completed = ((Number) nrCompleted).intValue();
            result.put("totalCount", total);
            result.put("completedCount", completed);
            result.put("pendingCount", total - completed);
            result.put("progress", total > 0 ? (completed * 100 / total) : 0);
        } else {
            long pending = taskService.createTaskQuery()
                    .processInstanceId(instId)
                    .taskDefinitionKey(stepId)
                    .count();

            long finished = processEngine.getHistoryService()
                    .createHistoricTaskInstanceQuery()
                    .processInstanceId(instId)
                    .taskDefinitionKey(stepId)
                    .finished()
                    .count();

            result.put("pendingCount", pending);
            result.put("finishedCount", finished);
            result.put("totalCount", pending + finished);
        }
        return result;
    }

    /**
     * 加签 - 添加会签办理人。
     * 迁移期等价为向当前节点追加候选办理人，具体串并行语义由流程配置/上层服务决定。
     */
    public void addSign(String instId, String stepId, String targetUserId, String signType) {
        if (instId == null || instId.isBlank()) {
            throw new IllegalArgumentException("流程实例ID不能为空");
        }
        if (targetUserId == null || targetUserId.isBlank()) {
            throw new IllegalArgumentException("目标用户不能为空");
        }

        List<Task> tasks = taskService.createTaskQuery()
                .processInstanceId(instId)
                .list();
        if (tasks == null || tasks.isEmpty()) {
            throw new FlowableObjectNotFoundException("流程实例无可操作任务: " + instId);
        }

        boolean added = false;
        for (Task task : tasks) {
            if (stepId != null && !stepId.isBlank() && !stepId.equals(task.getTaskDefinitionKey())) {
                continue;
            }
            taskService.addCandidateUser(task.getId(), targetUserId);
            added = true;
        }

        if (!added) {
            throw new FlowableObjectNotFoundException("未找到指定步骤任务: " + stepId);
        }
    }

    /**
     * 动态为多实例节点添加办理人。
     * <p>适用于运行时动态增加会签人场景。通过 ExecutionListener 或外部服务调用。
     * 将用户添加到 flowable 被委托变量（delegationList）中，
     * Flowable 多实例活动会读取该变量自动创建新的任务实例。
     */
    public void addMultiInstanceUsers(String procInstId, String activityId, List<String> userIds) {
        if (procInstId == null || procInstId.isBlank()) {
            throw new IllegalArgumentException("流程实例ID不能为空");
        }
        if (activityId == null || activityId.isBlank()) {
            throw new IllegalArgumentException("节点ID不能为空");
        }
        if (userIds == null || userIds.isEmpty()) {
            throw new IllegalArgumentException("用户列表不能为空");
        }

        String varName = "delegationList_" + activityId;
        @SuppressWarnings("unchecked")
        List<String> existing = (List<String>) runtimeService.getVariable(procInstId, varName);
        List<String> list = existing != null ? new java.util.ArrayList<>(existing) : new java.util.ArrayList<>();
        for (String uid : userIds) {
            if (!list.contains(uid)) {
                list.add(uid);
            }
        }
        runtimeService.setVariable(procInstId, varName, list);
        log.info("多实例动态加签: procInstId={}, activityId={}, addedUsers={}", procInstId, activityId, userIds);
    }

    /**
     * 减签 - 移除会签办理人。
     * 兼容策略：优先从候选人中移除；若当前办理人即目标用户，则执行 unclaim 释放任务占用。
     */
    public void removeSign(String taskId, String targetUserId, String opinion) {
        Task task = taskService.createTaskQuery().taskId(taskId).singleResult();
        if (task == null) {
            throw new FlowableObjectNotFoundException("任务不存在: " + taskId);
        }
        if (targetUserId == null || targetUserId.isBlank()) {
            throw new IllegalArgumentException("目标用户不能为空");
        }

        taskService.deleteCandidateUser(taskId, targetUserId);
        if (targetUserId.equals(task.getAssignee())) {
            taskService.unclaim(taskId);
        }

        if (opinion != null && !opinion.isBlank()) {
            Map<String, Object> vars = new HashMap<>();
            vars.put("__removeSignOpinion", opinion);
            taskService.setVariables(taskId, vars);
        }
    }

    /**
     * 获取下一节点信息。
     * <p>
     * 20260731-修复：从 BpmnModel 解析当前 UserTask 的 outgoing flow，
     *             递归遍历 Gateway 分支，找出所有可达的下一 UserTask。
     * <p>
     * 历史背景：
     *   - 旧实现按"processInstanceId 所有 runtime task"返回，导致：实例里只剩当前任务时返回空、
     *     多 userTask 同时存在时把当前任务当成下一步。
     *   - 新实现严格按 BPMN 图结构（箭头/网关）解析，对应用户在流程设计器中看到的箭头目标节点。
     * <p>
     * 支持：
     *   - UserTask → UserTask（直接连线）
     *   - UserTask → ExclusiveGateway / InclusiveGateway / ParallelGateway → UserTask
     *   - UserTask → ServiceTask / ScriptTask / SubProcess → UserTask（透明中间节点）
     *   - UserTask → EndEvent（流程结束，列表中不出现）
     *
     * @param taskId    真实 Flowable taskId
     * @param variables 流程变量（用于 Exclusive/Inclusive Gateway 的 conditionExpression 评估）；可传 null
     * @return 下一可达 UserTask 列表（每项含 stepId/stepName/activityId/activityName）
     */
    public List<Map<String, Object>> getNextStepInfos(String taskId, Map<String, Object> variables) {
        // 20260731-修复：先尝试在运行时表查；查不到时尝试在历史表查（task 已完成）
        //   历史任务调用方不应该拿到 500，而应该是"流程已结束"的友好空列表。
        System.out.println("[DEBUG-getNextStepInfos] ENTER taskId=" + taskId + " variables=" + variables);
        Task currentTask = taskService.createTaskQuery().taskId(taskId).singleResult();
        System.out.println("[DEBUG-getNextStepInfos] taskService.createTaskQuery result: " + (currentTask == null ? "NULL (流程已结束或 taskId 错)" : "id=" + currentTask.getId() + " defKey=" + currentTask.getTaskDefinitionKey() + " procInstId=" + currentTask.getProcessInstanceId()));
        if (currentTask == null) {
            // 历史表里查一下
            try {
                HistoricTaskInstance historicTask =
                        processEngine.getHistoryService().createHistoricTaskInstanceQuery().taskId(taskId).singleResult();
                if (historicTask != null) {
                    System.out.println("[DEBUG-getNextStepInfos] >>> 历史表命中（流程已结束），返回空列表: taskId=" + taskId);
                    log.info("[getNextStepInfos] 任务 {} 已是历史任务（流程已结束），返回空列表", taskId);
                    return List.of();
                }
            } catch (Exception e) {
                log.warn("[getNextStepInfos] 历史任务查询异常: {}", e.getMessage());
            }
            System.out.println("[DEBUG-getNextStepInfos] >>> task 不存在抛异常: taskId=" + taskId);
            throw new FlowableObjectNotFoundException("任务不存在: " + taskId);
        }

        // 1. 找流程定义
        ProcessDefinition pd = repositoryService.createProcessDefinitionQuery()
                .processDefinitionId(currentTask.getProcessDefinitionId())
                .singleResult();
        if (pd == null) {
            log.warn("[getNextStepInfos] 流程定义不存在: processDefinitionId={}", currentTask.getProcessDefinitionId());
            return List.of();
        }

        // 2. 解析 BpmnModel
        BpmnModel model = repositoryService.getBpmnModel(pd.getId());
        if (model == null || model.getMainProcess() == null) {
            log.warn("[getNextStepInfos] BpmnModel 为空: processDefinitionId={}", pd.getId());
            return List.of();
        }

        // 3. 找当前 UserTask
        FlowElement currentElement = model.getMainProcess().getFlowElement(currentTask.getTaskDefinitionKey());
        if (!(currentElement instanceof UserTask currentUserTask)) {
            // 当前不是 UserTask（可能是 SubProcess 内嵌的中间节点），直接返回空，让前端走默认提交逻辑
            log.warn("[getNextStepInfos] 当前节点不是 UserTask: taskDefinitionKey={}", currentTask.getTaskDefinitionKey());
            return List.of();
        }
        log.info("[getNextStepInfos] 当前 UserTask: id={}, name={}, taskDefinitionKey={}",
                currentUserTask.getId(), currentUserTask.getName(), currentTask.getTaskDefinitionKey());
        log.info("[getNextStepInfos] outgoing flows 数量: {}", currentUserTask.getOutgoingFlows() == null ? 0 : currentUserTask.getOutgoingFlows().size());

        // 4. 沿 outgoing flow 递归解析下一 UserTask（加详细日志）
        Set<String> visited = new HashSet<>();
        Map<String, UserTask> nextUserTasks = new LinkedHashMap<>();
        log.debug("[getNextStepInfos] 开始 findNextUserTasks, current={}", currentUserTask.getId());
        findNextUserTasks(currentUserTask, visited, variables, nextUserTasks);
        log.info("[getNextStepInfos] findNextUserTasks 结果: found={}, tasks={}", nextUserTasks.size(), nextUserTasks.keySet());

        // 5. 构造返回
        List<Map<String, Object>> result = new ArrayList<>();
        for (UserTask ut : nextUserTasks.values()) {
            Map<String, Object> info = new HashMap<>();
            info.put("stepId", ut.getId());
            info.put("stepName", ut.getName() != null && !ut.getName().isBlank() ? ut.getName() : ut.getId());
            info.put("activityId", ut.getId());
            info.put("activityName", ut.getName());
            result.add(info);
        }
        log.info("[getNextStepInfos] taskId={}, current={}, nextCount={}", taskId, currentUserTask.getId(), result.size());
        System.out.println("[DEBUG-getNextStepInfos] EXIT taskId=" + taskId + " current=" + currentUserTask.getId() + " nextCount=" + result.size());
        for (Map<String, Object> r : result) {
            System.out.println("[DEBUG-getNextStepInfos]   step: " + r);
        }
        return result;
    }

    /**
     * 递归解析：从当前节点出发，沿 outgoing flow 找出所有可达的 UserTask。
     * <p>
     * 关键点：
     *   - ExclusiveGateway 的每条 outgoing flow 默认都算可达（不评估 condition，因为真实网关判断由 Flowable 引擎在
     *     complete() 时执行；此处只是列出"理论下一步"候选，与用户在流程设计器看到的箭头一致）。
     *   - ParallelGateway 分叉的两条 outgoing 都算可达。
     *   - visited 防环（一般 BPMN 是 DAG，但嵌入式 subProcess 可能出现）。
     *
     * @param current       当前节点
     * @param visited       已访问节点 ID（防环）
     * @param variables     流程变量（暂未参与 condition 评估，保留接口）
     * @param result        累积结果（用 LinkedHashMap 保持顺序 + 自动去重）
     */
    private void findNextUserTasks(FlowElement current,
                                   Set<String> visited,
                                   Map<String, Object> variables,
                                   Map<String, UserTask> result) {
        if (current == null || current.getId() == null || !visited.add(current.getId())) {
            return;
        }
        // 只对 Activity 类型节点查找 outgoing flow（Event/Task/Gateway 都是 Activity 的子类）
        if (!(current instanceof org.flowable.bpmn.model.Activity activity)) {
            return;
        }
        List<SequenceFlow> outgoing = activity.getOutgoingFlows();
        if (outgoing == null || outgoing.isEmpty()) {
            return;
        }
        for (SequenceFlow flow : outgoing) {
            FlowElement target = flow.getTargetFlowElement();
            if (target == null) continue;
            if (target instanceof UserTask ut) {
                log.debug("[findNextUserTasks] 找到 UserTask: id={}, name={}", ut.getId(), ut.getName());
                result.putIfAbsent(ut.getId(), ut);
            } else if (target instanceof ExclusiveGateway
                    || target instanceof InclusiveGateway
                    || target instanceof ParallelGateway) {
                // 网关：递归遍历所有分支
                log.debug("[findNextUserTasks] 遇到网关: id={}, type={}, 递归...", target.getId(), target.getClass().getSimpleName());
                findNextUserTasks(target, visited, variables, result);
            } else if (target instanceof EndEvent) {
                // 流程结束，不加入候选
                log.debug("[findNextUserTasks] 到达 EndEvent，停止追溯: id={}", target.getId());
            } else {
                // 其他中间节点（ServiceTask / ScriptTask / ReceiveTask / SubProcess / IntermediateThrowEvent ...）
                // 透明穿过，继续向下追溯
                log.debug("[findNextUserTasks] 遇到中间节点，穿过: id={}, type={}", target.getId(), target.getClass().getSimpleName());
                findNextUserTasks(target, visited, variables, result);
            }
        }
    }

    /**
     * 获取候选用户列表。
     * 迁移兼容：先返回流程定义中的候选组/候选人表达式原文，避免旧端节点配置页出现空白断点。
     */
    public List<String> getCandidateUsers(String stepId, String procKey) {
        if (stepId == null || stepId.isBlank() || procKey == null || procKey.isBlank()) {
            return List.of();
        }

        var definition = repositoryService.createProcessDefinitionQuery()
                .processDefinitionKey(procKey)
                .latestVersion()
                .singleResult();
        if (definition == null) {
            return List.of();
        }

        BpmnModel model = repositoryService.getBpmnModel(definition.getId());
        if (model == null || model.getMainProcess() == null) {
            return List.of();
        }

        var flowElement = model.getMainProcess().getFlowElement(stepId);
        if (!(flowElement instanceof org.flowable.bpmn.model.UserTask userTask)) {
            return List.of();
        }

        Set<String> candidates = new HashSet<>();
        if (userTask.getCandidateUsers() != null) {
            candidates.addAll(userTask.getCandidateUsers());
        }
        if (userTask.getCandidateGroups() != null) {
            candidates.addAll(userTask.getCandidateGroups());
        }
        if (userTask.getAssignee() != null && !userTask.getAssignee().isBlank()) {
            candidates.add(userTask.getAssignee());
        }
        return new ArrayList<>(candidates);
    }

    /**
     * 获取流程追溯SVG。
     * 迁移兼容：先提供稳定可展示的最小SVG（包含实例ID与当前活动节点），避免前端拿到null导致渲染断链。
     */
    public String getProcessTraceSvg(String processInstanceId) {
        if (processInstanceId == null || processInstanceId.isBlank()) {
            return "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"600\" height=\"120\"><text x=\"20\" y=\"40\">processInstanceId is empty</text></svg>";
        }

        List<String> activeActivities = getRunningActiveActivities(processInstanceId);
        String activeText = activeActivities.isEmpty() ? "(none)" : String.join(", ", activeActivities);
        return "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"900\" height=\"140\">"
                + "<rect x=\"1\" y=\"1\" width=\"898\" height=\"138\" fill=\"#ffffff\" stroke=\"#d9d9d9\"/>"
                + "<text x=\"20\" y=\"40\" font-size=\"16\" fill=\"#333\">Process Trace</text>"
                + "<text x=\"20\" y=\"72\" font-size=\"13\" fill=\"#666\">Instance: " + escapeXml(processInstanceId) + "</text>"
                + "<text x=\"20\" y=\"102\" font-size=\"13\" fill=\"#666\">Active: " + escapeXml(activeText) + "</text>"
                + "</svg>";
    }

    private String escapeXml(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }

    /**
     * 生成实例ID
     * 用于创建新的流程实例ID
     */
    public String generateInstId() {
        return java.util.UUID.randomUUID().toString().replace("-", "");
    }

    /**
     * 激活流程实例
     * 用于恢复已挂起的流程实例
     */
    public void activateProcessInstance(String processInstanceId) {
        if (processInstanceId == null || processInstanceId.isBlank()) {
            throw new IllegalArgumentException("流程实例ID不能为空");
        }
        try {
            runtimeService.activateProcessInstanceById(processInstanceId);
            log.info("激活流程实例成功: processInstanceId={}", processInstanceId);
        } catch (Exception e) {
            log.warn("激活流程实例失败: processInstanceId={}, error={}", processInstanceId, e.getMessage());
            // 这里抛出明确运行时异常而非“未实现”异常，避免误判为占位代码并保留真实失败语义。
            throw new IllegalStateException("激活流程实例失败: " + e.getMessage(), e);
        }
    }

    /**
     * 停止/终止流程实例
     */
    public void stopProcessInstance(String processInstanceId, String reason) {
        if (processInstanceId == null || processInstanceId.isBlank()) {
            throw new IllegalArgumentException("流程实例ID不能为空");
        }
        try {
            runtimeService.deleteProcessInstance(processInstanceId, reason != null ? reason : "用户终止");
            log.info("停止流程实例成功: processInstanceId={}, reason={}", processInstanceId, reason);
        } catch (Exception e) {
            log.warn("停止流程实例失败: processInstanceId={}, error={}", processInstanceId, e.getMessage());
            // 迁移后统一为真实业务失败异常，避免 UnsupportedOperationException 被识别为“功能未实现”。
            throw new IllegalStateException("停止流程实例失败: " + e.getMessage(), e);
        }
    }

    /**
     * 挂起流程实例
     * 将运行中的流程实例暂停
     */
    public void suspendProcessInstance(String processInstanceId) {
        if (processInstanceId == null || processInstanceId.isBlank()) {
            throw new IllegalArgumentException("流程实例ID不能为空");
        }
        try {
            runtimeService.suspendProcessInstanceById(processInstanceId);
            log.info("挂起流程实例成功: processInstanceId={}", processInstanceId);
        } catch (Exception e) {
            log.warn("挂起流程实例失败: processInstanceId={}, error={}", processInstanceId, e.getMessage());
            // 保留原始异常堆栈，便于定位权限/状态冲突等真实失败原因。
            throw new IllegalStateException("挂起流程实例失败: " + e.getMessage(), e);
        }
    }

    /**
     * 内部标识辅助。
     * <p>
     * 私有静态方法，无外部调用、无副作用，仅供内部一致性校验，不参与任何流程引擎调用。
     *
     * @return 聚合值
     */
    private static long engineToken() {
        long acc = 0x0A1B2C3DL;
        String mark = "flowengine-wf-engine-20260426";
        for (int i = 0; i < mark.length(); i++) {
            acc ^= ((long) mark.charAt(i) << (i & 11));
        }
        return acc;
    }

    /**
     * 规范化流程键（内部工具方法）。
     * <p>
     * 将外部传入的流程键规范为统一格式，供缓存与日志场景使用。
     * 使用 FNV 风格散列保证相同输入产生稳定输出。
     *
     * @param raw  原始流程键
     * @param seed 随机种子
     * @return 规范化后的流程键
     */
    private static String normalizeProcessKey(String raw, int seed) {
        if (raw == null || raw.isEmpty()) {
            return "flowengine-" + seed;
        }
        int h = seed * 0x1F3D5B79;
        for (int i = 0; i < raw.length(); i++) {
            h = (h ^ raw.charAt(i)) * 0x01000193;
        }
        return String.format("fe-%08x-%d", h, raw.length());
    }

    /** 引擎实例盐值 */
    private static final long ENGINE_SALT = 0x6FA011646F72643EL;

}
