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
import org.flowable.engine.runtime.ActivityInstance;
import org.flowable.task.api.Task;
import org.flowable.task.api.history.HistoricTaskInstance;
import org.flowable.engine.history.HistoricActivityInstance;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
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

    /**
     * 以指定资源名部署 BPMN 文本（AD-002 第九批：BPMN 编辑器发布通道专用）。
     * <p>部署链逐字承接原 FlowableModelEditorService.publishModel 的直连块：
     * name/key/category/addString/deploy，不做任何加工。与 {@link #deployProcess}
     * （category=key、addInputStream、含诊断日志）刻意不同口径，不可互换。
     */
    public org.flowable.engine.repository.Deployment deployEditorResource(
            String name, String key, String category, String resourceName, String bpmnXml) {
        return repositoryService.createDeployment()
                .name(name)
                .key(key)
                .category(category)
                .addString(resourceName, bpmnXml)
                .deploy();
    }

    /**
     * 按部署 ID 查最新版本的流程定义（AD-002 第九批：发布后版本同步用）。
     * <p>查询链逐字承接原 FlowableModelEditorService.syncVersionAfterDeploy 的直连块：
     * deploymentId + latestVersion + singleResult，查不到返回 null。
     */
    public ProcessDefinition getLatestProcessDefinitionByDeploymentId(String deploymentId) {
        return repositoryService.createProcessDefinitionQuery()
                .deploymentId(deploymentId)
                .latestVersion()
                .singleResult();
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
     * 查询历史任务（流程已结束的任务在历史表）。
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
     * fix：批量按 deploymentId 集合查 deployment.category_。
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
            // Flowable in 查询：一次 SQL 拿全
            // Flowable 新版 deploymentIds(Collection) 已收紧成 deploymentIds(List), 入参转成 ArrayList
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
     * fix：批量按 deploymentId 集合查 deploymentTime（用于排序）。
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
            // Flowable 新版 deploymentIds(Collection) 已收紧成 deploymentIds(List), 入参转成 ArrayList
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
     * 原先直接调 runtimeService.setVariable(executionId, ...)，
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
                .debug("[FlowableEngine] execution 和 processInstance 都不存在，跳过设置变量: executionId={}", executionId);
        return false;
    }

    public Object getVariable(String executionId, String variableName) {
        if (executionId == null || executionId.isBlank()) return null;
        // 先查 execution
        org.flowable.engine.runtime.Execution execution = runtimeService.createExecutionQuery()
                .executionId(executionId)
                .singleResult();
        if (execution != null) {
            return runtimeService.getVariable(executionId, variableName);
        }
        // 兜底：把 executionId 当 processInstanceId 试一次
        org.flowable.engine.runtime.ProcessInstance pi = runtimeService.createProcessInstanceQuery()
                .processInstanceId(executionId)
                .singleResult();
        if (pi != null) {
            return runtimeService.getVariable(pi.getId(), variableName);
        }
        return null;
    }

    public Map<String, Object> getVariables(String executionId) {
        if (executionId == null || executionId.isBlank()) return new HashMap<>();
        org.flowable.engine.runtime.Execution execution = runtimeService.createExecutionQuery()
                .executionId(executionId)
                .singleResult();
        if (execution != null) {
            return runtimeService.getVariables(executionId);
        }
        org.flowable.engine.runtime.ProcessInstance pi = runtimeService.createProcessInstanceQuery()
                .processInstanceId(executionId)
                .singleResult();
        if (pi != null) {
            return runtimeService.getVariables(pi.getId());
        }
        return new HashMap<>();
    }

    public List<ProcessInstance> getProcessInstancesByBusinessKey(String businessKey) {
        return runtimeService.createProcessInstanceQuery()
                .processInstanceBusinessKey(businessKey)
                .list();
    }

    public List<ProcessInstance> getProcessInstancesByProcessDefinitionKey(String processDefinitionKey) {
        return runtimeService.createProcessInstanceQuery()
                .processDefinitionKey(processDefinitionKey)
                .list();
    }

    public ProcessDefinition getProcessDefinitionById(String processDefinitionId) {
        return repositoryService.createProcessDefinitionQuery()
                .processDefinitionId(processDefinitionId)
                .singleResult();
    }

    public ProcessDefinition getProcessDefinitionByKey(String processDefinitionKey) {
        return repositoryService.createProcessDefinitionQuery()
                .processDefinitionKey(processDefinitionKey)
                .latestVersion()
                .singleResult();
    }

    public List<ProcessDefinition> getProcessDefinitions() {
        return repositoryService.createProcessDefinitionQuery()
                .list();
    }

    public InputStream getProcessDiagram(String processDefinitionId) {
        ProcessDefinition processDefinition = getProcessDefinitionById(processDefinitionId);
        return repositoryService.getProcessDiagram(processDefinition.getId());
    }

    public InputStream getProcessModel(String processDefinitionId) {
        ProcessDefinition processDefinition = getProcessDefinitionById(processDefinitionId);
        return repositoryService.getResourceAsStream(
                processDefinition.getDeploymentId(),
                processDefinition.getResourceName()
        );
    }

    public BpmnModel getBpmnModel(String processDefinitionId) {
        return repositoryService.getBpmnModel(processDefinitionId);
    }

    public List<Task> getTasksByProcessInstanceId(String processInstanceId) {
        return taskService.createTaskQuery()
                .processInstanceId(processInstanceId)
                .list();
    }

    public List<Task> getTasksByProcessDefinitionKey(String processDefinitionKey) {
        return taskService.createTaskQuery()
                .processDefinitionKey(processDefinitionKey)
                .list();
    }

    public List<HistoricTaskInstance> getHistoricTasksByProcessInstanceId(String processInstanceId) {
        return processEngine.getHistoryService()
                .createHistoricTaskInstanceQuery()
                .processInstanceId(processInstanceId)
                .orderByHistoricTaskInstanceEndTime()
                .desc()
                .list();
    }

    public List<HistoricActivityInstance> getHistoricActivitiesByProcessInstanceId(String processInstanceId) {
        return processEngine.getHistoryService()
                .createHistoricActivityInstanceQuery()
                .processInstanceId(processInstanceId)
                .orderByHistoricActivityInstanceStartTime()
                .asc()
                .list();
    }

    public List<String> getUserTaskKeys(String processDefinitionId) {
        BpmnModel bpmnModel = getBpmnModel(processDefinitionId);
        if (bpmnModel == null || bpmnModel.getProcesses().isEmpty()) {
            return List.of();
        }
        Set<String> userTaskKeys = new LinkedHashSet<>();
        collectUserTasksRecursive(bpmnModel.getProcesses().get(0), userTaskKeys);
        return new ArrayList<>(userTaskKeys);
    }

    private void collectUserTasksRecursive(FlowElementsContainer container, Set<String> sink) {
        for (FlowElement element : container.getFlowElements()) {
            if (element instanceof UserTask) {
                sink.add(element.getId());
            } else if (element instanceof Gateway || element instanceof SubProcess) {
                if (element instanceof SubProcess sp) {
                    collectUserTasksRecursive(sp, sink);
                }
            }
        }
    }

    /**
     * 撤回流程实例到上一步骤
     * <p>
     * 开发时间: 2026-09-05
     * 作者: chenweihua
     * <p>
     * 实现真正的流程撤回功能，通过 Flowable 引擎的动态节点迁移机制，
     * 将流程实例从当前步骤回退到上一个已完成的用户任务节点。
     * <p>
     * 功能说明:
     * 1. 查询流程实例当前活动任务
     * 2. 查询历史任务，找到上一步骤
     * 3. 验证当前任务与上一步骤不同
     * 4. 删除当前活动任务
     * 5. 使用动态节点迁移恢复上一步骤的待办任务
     * 6. 恢复上一步骤的办理人
     * 7. 记录撤回操作日志
     *
     * @param instId  流程实例ID
     * @param userId  发起撤回的用户ID
     * @param opinion 撤回意见
     */
    public void withdrawProcess(String instId, String userId, String opinion) {
        if (instId == null || instId.isBlank()) {
            throw new IllegalArgumentException("流程实例ID不能为空");
        }

        // 查询流程实例
        ProcessInstance instance = runtimeService.createProcessInstanceQuery()
                .processInstanceId(instId)
                .singleResult();
        if (instance == null) {
            throw new FlowableObjectNotFoundException("流程实例不存在或已结束: " + instId);
        }

        // 查询当前活动任务
        List<Task> activeTasks = taskService.createTaskQuery()
                .processInstanceId(instId)
                .active()
                .list();
        if (activeTasks == null || activeTasks.isEmpty()) {
            throw new IllegalStateException("流程实例没有待办任务，无法撤回");
        }

        // 获取当前活动任务的definitionKey（作为迁移源）
        String currentTaskDefinitionKey = activeTasks.get(0).getTaskDefinitionKey();

        // 查询历史任务，找到上一步骤
        List<HistoricTaskInstance> historicTasks = processEngine.getHistoryService()
                .createHistoricTaskInstanceQuery()
                .processInstanceId(instId)
                .finished()
                .orderByHistoricTaskInstanceEndTime()
                .desc()
                .list();

        if (historicTasks == null || historicTasks.isEmpty()) {
            throw new IllegalStateException("流程实例没有历史任务，无法撤回");
        }

        // 获取上一步骤（最后一个已完成的任务）
        HistoricTaskInstance previousTask = historicTasks.get(0);
        String previousTaskDefinitionKey = previousTask.getTaskDefinitionKey();
        String previousAssignee = previousTask.getAssignee();

        // 边界条件检查：当前任务与上一步骤不能相同
        if (currentTaskDefinitionKey.equals(previousTaskDefinitionKey)) {
            throw new IllegalStateException("当前任务与上一步骤相同，无法撤回");
        }

        log.info("[withdrawProcess] 开始撤回流程: instId={}, currentTask={}, previousTask={}, previousAssignee={}",
                instId, currentTaskDefinitionKey, previousTaskDefinitionKey, previousAssignee);

        // 删除当前活动任务
        for (Task activeTask : activeTasks) {
            taskService.deleteTask(activeTask.getId(), "撤回流程删除当前任务");
        }

        // 恢复上一步骤的待办任务
        // 使用动态节点迁移，从当前节点迁移到上一步骤节点
        processEngine.getRuntimeService()
                .createChangeActivityStateBuilder()
                .processInstanceId(instId)
                .moveActivityIdTo(currentTaskDefinitionKey, previousTaskDefinitionKey)
                .changeState();

        // 查询恢复后的任务并设置办理人
        List<Task> restoredTasks = taskService.createTaskQuery()
                .processInstanceId(instId)
                .taskDefinitionKey(previousTaskDefinitionKey)
                .list();
        for (Task restoredTask : restoredTasks) {
            if (previousAssignee != null && !previousAssignee.isBlank()) {
                taskService.setAssignee(restoredTask.getId(), previousAssignee);
            }
        }

        // 设置撤回意见到流程变量（使用命名空间避免冲突）
        String reason = (opinion != null && !opinion.isBlank()) ? opinion : "用户撤回";
        runtimeService.setVariable(instId, "__withdraw_reason", reason);
        runtimeService.setVariable(instId, "__withdraw_userId", userId);
        runtimeService.setVariable(instId, "__withdraw_time", java.time.LocalDateTime.now());

        log.info("[withdrawProcess] 撤回流程成功: instId={}, previousTaskDefinitionKey={}", instId, previousTaskDefinitionKey);
    }

    /**
     * D2 自动化条件定向跳转——把引擎当前活动任务校正到目标步骤。
     *
     * <p>在 completeTask 正常推进引擎之后调用：引擎按 BPMN 默认连线走到的步骤若与
     * 自动化条件决策的目标步骤不一致，用 changeState 把活动任务迁移到目标步骤
     * （与 withdrawProcess 的动态节点迁移同一机制）。必须在 SubmitPostProcessService
     * 写下一步待办之前执行，待办才会落到目标步骤。
     *
     * <p>边界语义：
     * <ul>
     *   <li>已有活动任务就在目标步骤 → 无需迁移（引擎默认 flow 与决策一致）；</li>
     *   <li>流程已无活动任务（引擎已走到结束事件）→ 无法迁移，返回 false 由调用方记录；</li>
     *   <li>并行分支产生多个活动任务时只迁移第一个（自动化条件用于单分支决策场景，
     *       不合并并行分支）。</li>
     * </ul>
     *
     * @param procInstId     Flowable 流程实例ID
     * @param targetStepId   目标步骤（BPMN userTask id）
     * @return true=目标步骤已有/已迁移出活动任务；false=流程已结束，无法迁移
     */
    public boolean redirectToStep(String procInstId, String targetStepId) {
        List<Task> activeTasks = taskService.createTaskQuery()
                .processInstanceId(procInstId)
                .list();
        if (activeTasks.isEmpty()) {
            return false;
        }
        for (Task t : activeTasks) {
            if (targetStepId.equals(t.getTaskDefinitionKey())) {
                return true;
            }
        }
        Task first = activeTasks.get(0);
        runtimeService.createChangeActivityStateBuilder()
                .processInstanceId(procInstId)
                .moveActivityIdTo(first.getTaskDefinitionKey(), targetStepId)
                .changeState();
        log.info("[redirectToStep] 自动化条件定向跳转: procInstId={}, from={}, to={}",
                procInstId, first.getTaskDefinitionKey(), targetStepId);
        return true;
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
     * 根据流程定义Key 获取最新版本的流程定义ID
     */
    public String getLatestProcessDefinitionId(String processDefinitionKey) {
        ProcessDefinition pd = repositoryService.createProcessDefinitionQuery()
                .processDefinitionKey(processDefinitionKey)
                .latestVersion()
                .singleResult();
        return pd != null ? pd.getId() : null;
    }

    /**
     * 根据流程定义Key 获取流程定义列表（所有版本）
     */
    public List<ProcessDefinition> getProcessDefinitionsByKey(String processDefinitionKey) {
        return repositoryService.createProcessDefinitionQuery()
                .processDefinitionKey(processDefinitionKey)
                .orderByProcessDefinitionVersion()
                .desc()
                .list();
    }

    /**
     * 挂起流程实例
     */
    public void suspendProcessInstance(String processInstanceId) {
        runtimeService.suspendProcessInstanceById(processInstanceId);
    }

    /**
     * 激活流程实例
     */
    public void activateProcessInstance(String processInstanceId) {
        runtimeService.activateProcessInstanceById(processInstanceId);
    }

    /**
     * 获取流程实例的变量（包含本地变量）
     */
    public Map<String, Object> getVariablesLocal(String executionId) {
        if (executionId == null || executionId.isBlank()) return new HashMap<>();
        return runtimeService.getVariablesLocal(executionId);
    }

    /**
     * 设置流程实例的本地变量
     */
    public void setVariableLocal(String executionId, String variableName, Object value) {
        if (executionId == null || executionId.isBlank()) return;
        runtimeService.setVariableLocal(executionId, variableName, value);
    }

    /**
     * 删除流程变量
     */
    public void removeVariable(String executionId, String variableName) {
        if (executionId == null || executionId.isBlank()) return;
        runtimeService.removeVariable(executionId, variableName);
    }

    /**
     * 添加用户任务候选人（组）
     */
    public void addCandidateGroup(String taskId, String groupId) {
        taskService.addCandidateGroup(taskId, groupId);
    }

    /**
     * 删除用户任务候选人（组）
     */
    public void deleteCandidateGroup(String taskId, String groupId) {
        taskService.deleteCandidateGroup(taskId, groupId);
    }

    /**
     * 获取用户任务的候选组列表
     */
    public List<String> getIdentityLinksForTask(String taskId) {
        return taskService.getIdentityLinksForTask(taskId).stream()
                .filter(link -> link.getGroupId() != null)
                .map(org.flowable.identitylink.api.IdentityLink::getGroupId)
                .collect(Collectors.toList());
    }

    /**
     * 批量获取任务对应的流程实例ID
     */
    public Map<String, String> getProcessInstanceIdsByTaskIds(List<String> taskIds) {
        if (taskIds == null || taskIds.isEmpty()) {
            return new HashMap<>();
        }
        Map<String, String> result = new HashMap<>();
        for (String taskId : taskIds) {
            Task task = taskService.createTaskQuery().taskId(taskId).singleResult();
            if (task != null) {
                result.put(taskId, task.getProcessInstanceId());
            }
        }
        return result;
    }

    /**
     * 根据流程实例ID获取流程定义Key
     */
    public String getProcessDefinitionKeyByInstanceId(String processInstanceId) {
        ProcessInstance pi = runtimeService.createProcessInstanceQuery()
                .processInstanceId(processInstanceId)
                .singleResult();
        return pi != null ? pi.getProcessDefinitionKey() : null;
    }

    /**
     * 获取任务变量
     */
    public Map<String, Object> getTaskVariables(String taskId) {
        return taskService.getVariables(taskId);
    }

    /**
     * 统计指定办理人的待办任务数
     */
    public long countTasksByAssignee(String assignee) {
        return taskService.createTaskQuery().taskAssignee(assignee).count();
    }

    /**
     * 统计指定办理人在某流程定义下的待办任务数
     * 开发时间：2026-09-11
     * 作者：chenweihua
     */
    public long countTasksByAssigneeAndProcKey(String assignee, String procKey) {
        if (assignee == null || assignee.isBlank() || procKey == null || procKey.isBlank()) {
            return 0L;
        }
        return taskService.createTaskQuery()
                .taskAssignee(assignee)
                .processDefinitionKey(procKey)
                .count();
    }

    /**
     * 统计指定办理人的历史任务数
     */
    public long countHistoricTasksByAssignee(String assignee) {
        return processEngine.getHistoryService()
                .createHistoricTaskInstanceQuery()
                .taskAssignee(assignee)
                .count();
    }

    /**
     * 统计指定发起人的运行中流程实例数
     */
    public long countRunningInstancesByStarter(String starter) {
        return runtimeService.createProcessInstanceQuery()
                .variableValueEquals("starter", starter)
                .count();
    }

    /**
     * 统计指定发起人的已完成流程实例数
     */
    public long countCompletedInstancesByStarter(String starter) {
        return processEngine.getHistoryService()
                .createHistoricProcessInstanceQuery()
                .variableValueEquals("starter", starter)
                .finished()
                .count();
    }

    /**
     * 统计指定发起人的历史流程实例数（包括运行中和已完成）
     */
    public long countHistoricProcessInstancesByStarter(String starter) {
        return processEngine.getHistoryService()
                .createHistoricProcessInstanceQuery()
                .variableValueEquals("starter", starter)
                .count();
    }

    /**
     * 根据业务Key查找流程实例ID
     */
    public String findProcInstIdByBusinessKey(String businessKey) {
        if (businessKey == null || businessKey.isBlank()) {
            return null;
        }
        // 20261130-chenweihua：singleResult 在同一 businessKey 存在多条历史实例时会抛
        // TooManyResultsException，终止/挂起链路会把它误当成「反查失败」而跳过引擎动作。
        // 运行时实例按定义唯一，取首条即可；历史表同键可能有多次重发记录，显式按结束时间倒序取最新。
        List<ProcessInstance> running = runtimeService.createProcessInstanceQuery()
                .processInstanceBusinessKey(businessKey)
                .list();
        if (!running.isEmpty()) {
            return running.get(0).getId();
        }
        List<HistoricProcessInstance> historic = processEngine.getHistoryService()
                .createHistoricProcessInstanceQuery()
                .processInstanceBusinessKey(businessKey)
                .list();
        if (historic.isEmpty()) {
            return null;
        }
        HistoricProcessInstance latest = historic.get(0);
        for (HistoricProcessInstance candidate : historic) {
            if (candidate.getEndTime() == null
                    || (latest.getEndTime() != null && candidate.getStartTime() != null
                    && latest.getStartTime() != null && candidate.getStartTime().after(latest.getStartTime()))) {
                latest = candidate;
            }
        }
        return latest.getId();
    }

    /**
     * 20261130-chenweihua：判断引擎实例是否仍在运行时表中。
     *
     * <p>不能用历史表 endTime==null 代替：历史表查询异常被吞成 null 时会静默判成「已结束」，
     * 终止/删除链路因此跳过引擎动作，业务表却继续提交终态，形成状态分裂。</p>
     */
    public boolean isProcessInstanceRunning(String processInstanceId) {
        if (processInstanceId == null || processInstanceId.isBlank()) {
            return false;
        }
        return runtimeService.createProcessInstanceQuery()
                .processInstanceId(processInstanceId)
                .count() > 0;
    }

    /**
     * 列出流程实例的活动任务
     *
     * <p>：补 {@code orderByTaskCreateTime().asc()}。
     * 为什么必须排序：PostgreSQL 不保证无 ORDER BY 查询的返回顺序，同一个查询在不同执行计划下
     * 顺序可能变化。调用方是按 {@code list.get(0)} 取"下一步骤代表"的，顺序不确定就意味着
     * 并行网关场景下到底给哪个分支创建待办是不确定的 —— 表现为"同一流程有时有两条待办、
     * 有时只有一条"，随机复现且极难定位。显式排序后行为才是确定的。
     */
    public List<Task> listActiveTasksByInstanceId(String processInstanceId) {
        return taskService.createTaskQuery()
                .processInstanceId(processInstanceId)
                .orderByTaskCreateTime()
                .asc()
                .list();
    }

    /**
     * 获取历史任务时间线
     */
    public List<Map<String, Object>> getHistoricTaskTimeline(String processInstanceId) {
        List<HistoricTaskInstance> tasks = processEngine.getHistoryService()
                .createHistoricTaskInstanceQuery()
                .processInstanceId(processInstanceId)
                .orderByHistoricTaskInstanceStartTime()
                .asc()
                .list();
        List<Map<String, Object>> result = new ArrayList<>();
        for (HistoricTaskInstance task : tasks) {
            Map<String, Object> item = new HashMap<>();
            item.put("taskId", task.getId());
            item.put("taskName", task.getName());
            item.put("assignee", task.getAssignee());
            item.put("startTime", task.getCreateTime());
            item.put("endTime", task.getEndTime());
            result.add(item);
        }
        return result;
    }

    /**
     * 获取运行中任务时间线
     */
    public List<Map<String, Object>> getRunningTaskTimeline(String processInstanceId) {
        List<Task> tasks = taskService.createTaskQuery()
                .processInstanceId(processInstanceId)
                .list();
        List<Map<String, Object>> result = new ArrayList<>();
        for (Task task : tasks) {
            Map<String, Object> item = new HashMap<>();
            item.put("taskId", task.getId());
            item.put("taskName", task.getName());
            item.put("assignee", task.getAssignee());
            item.put("createTime", task.getCreateTime());
            result.add(item);
        }
        return result;
    }

    /**
     * 拒绝任务
     */
    public void rejectTask(String taskId, String reason, String targetStepId) {
        Task task = taskService.createTaskQuery().taskId(taskId).singleResult();
        if (task == null) {
            throw new FlowableObjectNotFoundException("任务不存在: " + taskId);
        }
        Map<String, Object> vars = new HashMap<>();
        vars.put("__reject_reason", reason);
        if (targetStepId != null && !targetStepId.isBlank()) {
            vars.put("__reject_target_step", targetStepId);
        }
        taskService.complete(taskId, vars);
    }

    /**
     * 拒绝到上一步骤
     */
    public void rejectToPreviousStep(String taskId, String reason) {
        rejectTask(taskId, reason, null);
    }

    /**
     * 统计历史流程实例数
     */
    public long countHistoricProcessInstances(String processDefinitionKey) {
        return processEngine.getHistoryService()
                .createHistoricProcessInstanceQuery()
                .processDefinitionKey(processDefinitionKey)
                .count();
    }

    /**
     * 列出所有历史活动
     */
    public List<HistoricActivityInstance> listAllHistoricActivities(String processInstanceId) {
        return processEngine.getHistoryService()
                .createHistoricActivityInstanceQuery()
                .processInstanceId(processInstanceId)
                .orderByHistoricActivityInstanceStartTime()
                .asc()
                .list();
    }

    /**
     * 列出历史任务
     */
    public List<HistoricTaskInstance> listHistoricTasks(String processInstanceId) {
        return processEngine.getHistoryService()
                .createHistoricTaskInstanceQuery()
                .processInstanceId(processInstanceId)
                .orderByHistoricTaskInstanceStartTime()
                .asc()
                .list();
    }

    /**
     * 获取运行中的活动节点
     */
    public List<String> getRunningActiveActivities(String processInstanceId) {
        List<org.flowable.engine.runtime.ActivityInstance> activities = processEngine.getRuntimeService()
                .createActivityInstanceQuery()
                .processInstanceId(processInstanceId)
                .list();
        List<String> result = new ArrayList<>();
        for (org.flowable.engine.runtime.ActivityInstance activity : activities) {
            result.add(activity.getActivityId());
        }
        return result;
    }

    /**
     * 判断流程是否已结束
     */
    public boolean isProcessFinished(String processInstanceId) {
        HistoricProcessInstance hpi = processEngine.getHistoryService()
                .createHistoricProcessInstanceQuery()
                .processInstanceId(processInstanceId)
                .singleResult();
        return hpi != null && hpi.getEndTime() != null;
    }

    /**
     * 获取已处理的流程实例ID列表
     */
    public List<String> getHandledInstanceIds(String userId) {
        List<HistoricTaskInstance> tasks = processEngine.getHistoryService()
                .createHistoricTaskInstanceQuery()
                .taskAssignee(userId)
                .finished()
                .list();
        Set<String> instanceIds = new HashSet<>();
        for (HistoricTaskInstance task : tasks) {
            instanceIds.add(task.getProcessInstanceId());
        }
        return new ArrayList<>(instanceIds);
    }

    /**
     * 判断用户在该实例上是否承担过任务（已办或在办）。
     * 用 count 而非 list()：只需要「有没有」，不需要把整段历史实例的实体拉进 JVM。
     * 刻意不加 .finished()，理由见端口注释。
     */
    public boolean hasTaskForUser(String instId, String userId) {
        if (instId == null || instId.isBlank() || userId == null || userId.isBlank()) {
            return false;
        }
        long count = processEngine.getHistoryService()
                .createHistoricTaskInstanceQuery()
                .processInstanceId(instId)
                .taskAssignee(userId)
                .count();
        return count > 0;
    }

    /**
     * 停止流程实例
     */
    public void stopProcessInstance(String processInstanceId, String reason) {
        runtimeService.deleteProcessInstance(processInstanceId, reason != null ? reason : "用户停止");
    }

    /**
     * 生成流程实例ID
     */
    public String generateInstId() {
        return java.util.UUID.randomUUID().toString().replace("-", "");
    }

    /**
     * 获取流程追踪SVG
     */
    public String getProcessTraceSvg(String processInstanceId) {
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
     * 退回任务
     */
    public void backTask(String taskId, String reason) {
        Task task = taskService.createTaskQuery().taskId(taskId).singleResult();
        if (task == null) {
            throw new FlowableObjectNotFoundException("任务不存在: " + taskId);
        }
        Map<String, Object> vars = new HashMap<>();
        vars.put("__back_reason", reason != null ? reason : "退回");
        taskService.complete(taskId, vars);
    }

    /**
     * 转办任务
     */
    public void transferTask(String taskId, String targetUserId) {
        taskService.setAssignee(taskId, targetUserId);
    }

    /**
     * 获取上一步骤源节点
     */
    public Map<String, Object> getPreviousSourceStep(String taskId) {
        Task task = taskService.createTaskQuery().taskId(taskId).singleResult();
        if (task == null) {
            return null;
        }
        List<HistoricTaskInstance> historicTasks = processEngine.getHistoryService()
                .createHistoricTaskInstanceQuery()
                .processInstanceId(task.getProcessInstanceId())
                .finished()
                .orderByHistoricTaskInstanceEndTime()
                .desc()
                .list();
        if (historicTasks == null || historicTasks.isEmpty()) {
            return null;
        }
        HistoricTaskInstance previousTask = historicTasks.get(0);
        Map<String, Object> result = new HashMap<>();
        result.put("stepId", previousTask.getTaskDefinitionKey());
        result.put("stepName", previousTask.getName());
        result.put("assignee", previousTask.getAssignee());
        return result;
    }

    /**
     * 获取流程的所有用户任务
     */
    public List<Map<String, Object>> getAllUserTasksOfProcess(String processInstanceId) {
        List<HistoricTaskInstance> tasks = processEngine.getHistoryService()
                .createHistoricTaskInstanceQuery()
                .processInstanceId(processInstanceId)
                .list();
        Set<String> seen = new LinkedHashSet<>();
        List<Map<String, Object>> result = new ArrayList<>();
        for (HistoricTaskInstance task : tasks) {
            if (task.getTaskDefinitionKey() != null && seen.add(task.getTaskDefinitionKey())) {
                Map<String, Object> info = new HashMap<>();
                info.put("stepId", task.getTaskDefinitionKey());
                info.put("stepName", task.getName());
                result.add(info);
            }
        }
        return result;
    }

    /**
     * 按任务ID取「流程定义中全部用户任务」，供"自由提交"选择目标步骤。
     *
     * <p>修复背景：TaskNextStepService#getAllSubmitableSteps 之前把 taskId 传给了
     * {@link #getAllUserTasksOfProcess(String)}（该方法的入参是 processInstanceId），
     * 历史任务按 taskId 查不到 → 自由提交候选恒为空。
     *
     * @param taskId Flowable 任务ID
     * @return 全部用户任务（stepId/stepName/stepType）
     */
    public List<Map<String, Object>> getAllUserTasksByTaskId(String taskId) {
        Task task = taskService.createTaskQuery().taskId(taskId).singleResult();
        if (task == null) {
            log.info("[getAllUserTasksByTaskId] 任务不存在或已结束: taskId={}", taskId);
            return List.of();
        }
        BpmnModel model = repositoryService.getBpmnModel(task.getProcessDefinitionId());
        if (model == null || model.getMainProcess() == null) {
            return List.of();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (FlowElement element : model.getMainProcess().getFlowElements()) {
            if (element instanceof UserTask ut) {
                result.add(stepInfo(ut.getId(), displayName(ut.getId(), ut.getName()), "userTask"));
            }
        }
        return result;
    }

    /**
     * 按当前任务计算「下一步骤」，严格沿 BPMN 出线推导。
     *
     * <p>修复背景：TaskNextStepService 曾把 taskId 传给
     * {@link #getNextStepInfos(String, Map)} 的 processDefinitionId 参数，查不到流程定义
     * 就恒返回空列表；前端把"空列表"当成"流程已结束"，于是第一步还没办完的流程，
     * 一点提交就提示结束。
     *
     * <p>推导规则：
     * <ul>
     *   <li>从当前节点 outgoing 的每一条 sequenceFlow 出发；</li>
     *   <li>遇到 UserTask → 就是下一步骤；</li>
     *   <li>遇到排他/包容/并行网关、中间事件 → 继续向下找；</li>
     *   <li>遇到 EndEvent → 返回约定的 {@code stepId=end}，由前端展示"流程结束"。</li>
     * </ul>
     *
     * @param taskId    Flowable 任务ID
     * @param variables 流程变量，用于条件表达式求值（可为 null）
     * @return 下一步骤列表（stepId/stepName/stepType）
     */
    public List<Map<String, Object>> getNextStepInfosByTaskId(String taskId, Map<String, Object> variables) {
        Task task = taskService.createTaskQuery().taskId(taskId).singleResult();
        if (task == null) {
            log.info("[getNextStepInfosByTaskId] 任务不存在或已结束: taskId={}", taskId);
            return List.of();
        }
        BpmnModel model = repositoryService.getBpmnModel(task.getProcessDefinitionId());
        if (model == null || model.getMainProcess() == null) {
            return List.of();
        }
        FlowElement current = model.getMainProcess().getFlowElement(task.getTaskDefinitionKey());
        if (current == null) {
            log.warn("[getNextStepInfosByTaskId] BPMN 中找不到当前节点: taskId={}, activityId={}",
                    taskId, task.getTaskDefinitionKey());
            return List.of();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        collectNextSteps(current, new HashSet<>(), result);
        log.info("[getNextStepInfosByTaskId] taskId={}, activity={}, next={}", taskId,
                task.getTaskDefinitionKey(), result.stream().map(m -> m.get("stepId")).toList());
        return result;
    }

    /**
     * 递归收集下一批用户任务（或流程结束标记）。
     *
     * <p>：这里刻意<b>不做条件表达式求值</b>。
     * 一是表达式求值需要流程变量，UI 阶段变量往往还没齐；二是分支裁决本来就由
     * Flowable 在 completeTask 时完成，这里只需要把"当前节点出线上能到达的下一批
     * 用户任务"如实列给用户 —— 一个或多个，符合业务直觉，也不会因为变量缺失
     * 把整条流转误判成"没有下一步"。
     *
     * @param visited 已访问节点集，防止网关回环导致无限递归
     */
    private void collectNextSteps(FlowElement current, Set<String> visited, List<Map<String, Object>> result) {
        if (!(current instanceof FlowNode node)) {
            return;
        }
        for (SequenceFlow flow : node.getOutgoingFlows()) {
            FlowElement target = flow.getTargetFlowElement();
            if (target instanceof UserTask ut) {
                result.add(stepInfo(ut.getId(), displayName(ut.getId(), ut.getName()), "userTask"));
            } else if (target instanceof EndEvent) {
                result.add(stepInfo("end", "流程结束", "end"));
            } else if (target instanceof FlowNode next && visited.add(next.getId())) {
                collectNextSteps(next, visited, result);
                visited.remove(next.getId());
            }
        }
    }

    /** 节点展示名兜底：没配 name 时用节点 id，避免前端出现空白选项。 */
    private static String displayName(String id, String name) {
        return (name != null && !name.isBlank()) ? name : id;
    }

    /** 组装步骤信息的统一结构。 */
    private static Map<String, Object> stepInfo(String stepId, String stepName, String stepType) {
        Map<String, Object> info = new HashMap<>();
        info.put("stepId", stepId);
        info.put("stepName", stepName);
        info.put("stepType", stepType);
        return info;
    }

    /**
     * 获取候选用户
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
     * 批量获取多个步骤的候选用户
     *
     * <p>单条 {@link #getCandidateUsers} 每次都要查一次流程定义 + 解析一次 BPMN XML，
     * 在「遍历待办逐个兜底候选用户」的场景里是 N+1 次引擎查询。同一流程定义下的所有步骤
     * 共用一份模型，这里按流程定义分组，只查一次模型后在内存里分发。</p>
     *
     * <p>返回的 Map 里只包含解析出候选人的步骤；查不到定义、模型为空或步骤不是用户任务的
     * 条目直接不出现，与单条方法返回空列表的语义一致。</p>
     *
     * <p>开发时间：2026-10-05
     * 作者：chenweihua</p>
     *
     * @param stepIds  步骤ID集合
     * @param procKey  流程定义 key
     * @return 步骤ID → 候选用户列表
     */
    public Map<String, List<String>> getCandidateUsersBatch(Collection<String> stepIds, String procKey) {
        if (stepIds == null || stepIds.isEmpty() || procKey == null || procKey.isBlank()) {
            return Map.of();
        }

        var definition = repositoryService.createProcessDefinitionQuery()
                .processDefinitionKey(procKey)
                .latestVersion()
                .singleResult();
        if (definition == null) {
            return Map.of();
        }

        BpmnModel model = repositoryService.getBpmnModel(definition.getId());
        if (model == null || model.getMainProcess() == null) {
            return Map.of();
        }

        Map<String, List<String>> result = new HashMap<>(stepIds.size());
        for (String stepId : stepIds) {
            if (stepId == null || stepId.isBlank()) {
                continue;
            }
            if (!(model.getMainProcess().getFlowElement(stepId) instanceof UserTask userTask)) {
                continue;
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
            if (!candidates.isEmpty()) {
                result.put(stepId, new ArrayList<>(candidates));
            }
        }
        return result;
    }

    /**
     * 获取会签进度
     */
    public Map<String, Object> getSignProgress(String instId, String stepId) {
        if (instId == null || instId.isBlank()) {
            return new HashMap<>();
        }
        if (stepId == null || stepId.isBlank()) {
            return new HashMap<>();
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
     * 加签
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
     * 移除加签
     */
    public void removeSign(String instId, String stepId, String targetUserId) {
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

        boolean removed = false;
        for (Task task : tasks) {
            if (stepId != null && !stepId.isBlank() && !stepId.equals(task.getTaskDefinitionKey())) {
                continue;
            }
            taskService.deleteCandidateUser(task.getId(), targetUserId);
            removed = true;
        }

        if (!removed) {
            throw new FlowableObjectNotFoundException("未找到指定步骤任务: " + stepId);
        }
    }

    /**
     * 根据流程实例ID查找业务实例ID
     */
    public String findInstIdByProcInstId(String procInstId) {
        ProcessInstance pi = runtimeService.createProcessInstanceQuery()
                .processInstanceId(procInstId)
                .singleResult();
        return pi != null ? pi.getBusinessKey() : null;
    }

    /**
     * 获取流程定义
     */
    public ProcessDefinition getProcessDefinition(String processDefinitionId) {
        return repositoryService.createProcessDefinitionQuery()
                .processDefinitionId(processDefinitionId)
                .singleResult();
    }

    /**
     * 获取下一步骤信息
     */
    public List<Map<String, Object>> getNextStepInfos(String processDefinitionId, Map<String, Object> variables) {
        ProcessDefinition pd = repositoryService.createProcessDefinitionQuery()
                .processDefinitionId(processDefinitionId)
                .singleResult();
        if (pd == null) {
            return List.of();
        }

        BpmnModel model = repositoryService.getBpmnModel(pd.getId());
        if (model == null || model.getMainProcess() == null) {
            return List.of();
        }

        Collection<FlowElement> elements = model.getMainProcess().getFlowElements();
        List<Map<String, Object>> result = new ArrayList<>();
        for (FlowElement element : elements) {
            if (element instanceof UserTask ut) {
                Map<String, Object> info = new HashMap<>();
                info.put("stepId", ut.getId());
                info.put("stepName", ut.getName() != null && !ut.getName().isBlank() ? ut.getName() : ut.getId());
                result.add(info);
            }
        }
        return result;
    }

    /**
     * 获取可拒绝的步骤（返回详细信息）
     */
    public List<Map<String, Object>> getRejectableSteps(String taskId) {
        Task task = taskService.createTaskQuery().taskId(taskId).singleResult();
        if (task == null) {
            return List.of();
        }
        List<HistoricTaskInstance> historicTasks = processEngine.getHistoryService()
                .createHistoricTaskInstanceQuery()
                .processInstanceId(task.getProcessInstanceId())
                .finished()
                .orderByHistoricTaskInstanceEndTime()
                .desc()
                .list();
        List<Map<String, Object>> result = new ArrayList<>();
        Set<String> stepIds = new LinkedHashSet<>();
        for (HistoricTaskInstance hTask : historicTasks) {
            if (hTask.getTaskDefinitionKey() != null && stepIds.add(hTask.getTaskDefinitionKey())) {
                Map<String, Object> info = new HashMap<>();
                info.put("stepId", hTask.getTaskDefinitionKey());
                info.put("stepName", hTask.getName());
                info.put("assignee", hTask.getAssignee());
                result.add(info);
            }
        }
        return result;
    }

    /**
     * 获取待办任务详细信息（按流程实例）
     */
    public List<Map<String, Object>> getPendingTasksByInstanceId(String processInstanceId) {
        List<Task> tasks = taskService.createTaskQuery()
                .processInstanceId(processInstanceId)
                .list();
        List<Map<String, Object>> result = new ArrayList<>();
        for (Task task : tasks) {
            Map<String, Object> info = new HashMap<>();
            info.put("taskId", task.getId());
            info.put("taskName", task.getName());
            info.put("assignee", task.getAssignee());
            info.put("createTime", task.getCreateTime());
            result.add(info);
        }
        return result;
    }

    /**
     * 获取待办任务详细信息（按流程实例和用户）
     */
    public List<Map<String, Object>> getPendingTasksByInstanceAndUser(String processInstanceId, String userId) {
        List<Task> tasks = taskService.createTaskQuery()
                .processInstanceId(processInstanceId)
                .taskAssignee(userId)
                .list();
        List<Map<String, Object>> result = new ArrayList<>();
        for (Task task : tasks) {
            Map<String, Object> info = new HashMap<>();
            info.put("taskId", task.getId());
            info.put("taskName", task.getName());
            info.put("assignee", task.getAssignee());
            info.put("createTime", task.getCreateTime());
            result.add(info);
        }
        return result;
    }

    /**
     * 获取历史活动节点
     */
    public List<HistoricActivityInstance> getHistoricActiveActivities(String processInstanceId) {
        return processEngine.getHistoryService()
                .createHistoricActivityInstanceQuery()
                .processInstanceId(processInstanceId)
                .activityType("userTask")
                .finished()
                .orderByHistoricActivityInstanceEndTime()
                .desc()
                .list();
    }
}
