package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter;
import org.flowengine.workflow.application.workflow.dto.ExternalApplyDTO;
import org.flowengine.workflow.application.workflow.dto.ExternalConfigDTO;
import org.flowengine.workflow.application.workflow.dto.ExternalStartDTO;
import org.flowengine.workflow.application.workflow.dto.StartStepInitContext;
import org.flowengine.workflow.application.workflow.enums.StartMode;
import org.flowengine.workflow.application.workflow.enums.TriggerScene;
import org.flowengine.workflow.application.workflow.vo.ExternalConfigVO;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowengine.workflow.infrastructure.workflow.mapper.ExternalConfigMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.ModelMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepSignUserMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.*;
import org.flowable.engine.repository.Deployment;
import org.flowable.engine.runtime.ProcessInstance;
import org.flowable.engine.runtime.ProcessInstanceBuilder;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 外部系统使用服务 - 对应 flowsvc 的 ExternalUseController
 */
@Service
@RequiredArgsConstructor
public class ExternalUseService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ExternalUseService.class);

    private final ProcInfoMapper procInfoMapper;
    private final ModelMapper modelMapper;
    private final ProcessApplicationService processApplicationService;
    private final ExternalConfigMapper externalConfigMapper;
    private final InstInfoMapper instInfoMapper;
    private final FlowableEngineService flowableEngineService;
    private final StepSignUserMapper stepSignUserMapper;
    // 20260717-新增：复用统一的"启动步骤初始化"逻辑，避免与 ProcessInstanceApplicationService.start 双轨实现
    private final WorkflowStartStepApplicationService workflowStartStepApplicationService;
    // 20260724-新增：L3 副作用（通知 / 抄送 / WebSocket 推送）异步化 —— 外部启动成功后发事件
    private final ApplicationEventPublisher applicationEventPublisher;

    public Map<String, Object> generateExternalLink(String procId, String loginName) {
        if (procId == null || procId.isBlank()) {
            throw new WorkflowBusinessException("流程ID不能为空");
        }
        Map<String, Object> result = new HashMap<>();
        StringBuilder url = new StringBuilder("/workflow/workflow/external/start?procId=").append(procId);
        if (loginName != null && !loginName.isBlank()) {
            url.append("&loginName=").append(loginName);
        }
        result.put("procId", procId);
        result.put("url", url.toString());
        result.put("linkUrl", url.toString());
        result.put("openUrl", url.toString());
        result.put("enabled", true);
        result.put("success", true);
        return result;
    }

    public void updateExternalEnabled(String configId, boolean enabled) {
        if (configId == null || configId.isBlank()) {
            throw new WorkflowBusinessException("配置ID不能为空");
        }
        ExternalConfigPO config = externalConfigMapper.selectById(configId);
        if (config == null) {
            throw new WorkflowBusinessException("外部配置不存在");
        }
        config.setEnabled(enabled ? 1 : 0);
        config.setStatus(enabled ? 1 : 0);
        config.setUpdateTime(LocalDateTime.now());
        externalConfigMapper.updateById(config);
    }

    /**
     * 外部系统启动流程
     * 对应 flowsvc 的外部系统启动流程
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> startProcess(ExternalStartDTO dto) {
        log.info("外部系统启动流程: procId={}, loginName={}", dto.getProcId(), dto.getLoginName());

        // 1. 验证外部鉴权（20261017-R2B R2-040/R2-041：apiKey 由可选改为必填，无有效 apiKey 拒绝，堵住可绕过入口）
        if (dto.getApiKey() == null || dto.getApiKey().isBlank()) {
            throw new WorkflowBusinessException("APIKey不能为空");
        }
        ExternalConfigPO config = validateApiKey(dto.getApiKey());
        validateProcAccess(config, dto.getProcId());

        // 2. 验证流程存在
        ProcInfoPO procInfo = procInfoMapper.selectByProcId(dto.getProcId());
        if (procInfo == null) {
            throw new WorkflowBusinessException("流程不存在");
        }

        // 3. 验证模型存在
        ModelPO model = modelMapper.selectByModelId(procInfo.getModelid());
        if (model == null) {
            throw new WorkflowBusinessException("流程模型不存在");
        }

        // 3. 使用游客身份或指定用户启动流程
        String loginName = dto.getLoginName();
        if (loginName == null || loginName.isEmpty()) {
            loginName = "guest"; // 默认游客
        }

        // 4. 构建流程变量
        Map<String, Object> variables = dto.getVariables();
        if (variables == null) {
            variables = new HashMap<>();
        }
        // 设置发起人
        variables.put("starter", loginName);
        variables.put("businessKey", dto.getBusinessKey());
        variables.put("title", dto.getTitle());

        // 5. 启动流程实例
        ProcessInstance processInstance = null;
        try {
            // 获取流程定义的key
            String processDefinitionKey = procInfo.getProcKey();

            // 使用流程定义Key启动
            processInstance = flowableEngineService.startProcessInstance(
                    processDefinitionKey,
                    dto.getBusinessKey(),
                    variables
            );

            log.info("Flowable流程启动成功: instanceId={}", processInstance.getId());

        } catch (Exception e) {
            log.error("Flowable流程启动失败: {}", e.getMessage(), e);
            // 如果Flowable启动失败，记录业务数据
        }

        // 6. 保存流程实例信息
        InstInfoPO instInfo = new InstInfoPO();
        instInfo.setInstId(processInstance != null ? processInstance.getId() : UUID.randomUUID().toString());
        instInfo.setName(dto.getTitle());
        instInfo.setProcId(dto.getProcId());
        instInfo.setProcKey(procInfo.getProcKey());
        instInfo.setModelid(procInfo.getModelid());
        instInfo.setStarter(loginName);
        instInfo.setStartime(LocalDateTime.now());
        instInfo.setStatus(1); // 申请中
        instInfo.setBusinessKey(dto.getBusinessKey());
        instInfo.setBusinessType(dto.getBusinessType());
        // 20260801-修复：fe_wf_inst_info.num 是 NOT NULL，必须赋值
        instInfo.setNum("NUM" + System.currentTimeMillis());
        instInfo.setCreateTime(LocalDateTime.now());
        instInfoMapper.insert(instInfo);

        // 7. 20260717-修复：复用 WorkflowStartStepApplicationService 初始化第一个步骤的待办
        //    外部发起场景（功能说明 13 行）：第一个步骤的待办人按 step_setting 配置解析，
        //    由 service 内部按 StepUserType（user/dept/role/flowStarter 等）逐一解析；
        //    若配置缺失则降级为发起人。inst_info 的 current_step_id 等字段也会被一并回填。
        //
        // 20260724-重构：L3 副作用（通知 / 抄送 / WebSocket 推送）改为发布 InstanceStartedEvent，
        // 由 InstanceStartedEventListener 在 @TransactionalEventListener(AFTER_COMMIT) 阶段异步消费。
        // 关键是接收 initStartStep 的 StartStepResult，从中拿到真实的待办人集合，
        // 不能再像之前那样只放 starterId（外部发起场景会有多个待办人）。
        java.util.Set<String> assigneeUsers = new java.util.LinkedHashSet<>();
        if (processInstance != null) {
            try {
                StartStepInitContext stepCtx = StartStepInitContext.builder()
                        .instId(instInfo.getInstId())
                        .procId(procInfo.getProcId())
                        .procKey(procInfo.getProcKey())
                        .starterId(loginName)
                        .startMode(StartMode.EXTERNAL_START)
                        .triggerScene(TriggerScene.EXTERNAL_INTEGRATION)
                        .variables(variables)
                        // 20260802-修复：把启动时的 model.id 带给 step_sign_user.model_id（字符串）
                        //   否则 step_sign_user.model_id 留空，下次再查 step_setting 会找不到对应版本
                        .procVersion(instInfo.getProcVersion())
                        .modelId(instInfo.getModelid() != null && !instInfo.getModelid().isBlank()
                                && !instInfo.getModelid().contains(":")
                                ? instInfo.getModelid() : null)
                        .build();
                WorkflowStartStepApplicationService.StartStepResult stepResult =
                        workflowStartStepApplicationService.initStartStep(stepCtx);
                // 20261015-chenweihua（P1-09）：与手动发起保持同一口径——首个步骤初始化失败即启动失败。
                // 外部集成场景同样不能留下"已启动但零待办"的实例，否则对接方拿到成功响应，
                // 业务却永远推进不下去，且只能在流程列表里看到一条能点开却无人可办的记录。
                if (stepResult != null && stepResult.isFailed()) {
                    log.error("[启动-外部] 生成第一个步骤待办失败，启动回滚: instId={}, reason={}",
                            instInfo.getInstId(), stepResult.getFailureReason());
                    throw new WorkflowBusinessException(
                            "流程启动失败：" + stepResult.getFailureReason());
                }
                if (stepResult != null && stepResult.getAssigneeUsers() != null) {
                    assigneeUsers.addAll(stepResult.getAssigneeUsers());
                }
                // 兜底：极端情况下 initStartStep 失败但当前方法没抛异常
                if (assigneeUsers.isEmpty()) {
                    assigneeUsers.add(loginName);
                }
            } catch (WorkflowBusinessException e) {
                // P1-09：启动失败语义原样上抛触发回滚。
                throw e;
            } catch (Exception e) {
                // 步骤初始化失败不影响流程已启动的事实
                if (assigneeUsers.isEmpty()) {
                    assigneeUsers.add(loginName);
                }
                log.warn("[启动-外部] 生成第一个步骤待办失败: instId={}, err={}",
                        instInfo.getInstId(), e.getMessage(), e);
            }
        } else {
            // Flowable 启动失败场景，assigneeUsers 填 starter 用于通知兜底
            assigneeUsers.add(loginName);
        }

        // 20260724-新增：发布 InstanceStartedEvent 触发 L3 副作用。
        // 因为本方法本身在 @Transactional 里，publishEvent 会让监听器在事务 commit 之后异步消费。
        // 监听器找不到 active task 时（processInstance == null）会跳过通知，但事件仍然会被记录。
        try {
            // 20260724-修复-Bug：initStartStep 内部 updateInstInfoCurrentStep 写的是数据库，
            // 本对象的 instInfo PO 没刷新。从数据库再读一次拿到回填后的 currentStepId/currentStepName/taskid，
            // 否则监听器收到的 firstStepName 是 null，通知标题/内容就空了。
            //
            // 20260724-再修-Bug：InstInfoPO 字段是 stepid / currentStepId / currentStepName / taskid，
            // Lombok 生成的方法是 getStepid() / getCurrentStepId() / getCurrentStepName() / getTaskid()，
            // 之前用 getStepId() / getTaskId() 编译都过不了。
            InstInfoPO refreshed = instInfoMapper.selectByInstId(instInfo.getInstId());
            String firstStepId = refreshed != null ? refreshed.getCurrentStepId() : instInfo.getCurrentStepId();
            String firstStepName = refreshed != null ? refreshed.getStepName() : instInfo.getStepName();
            String firstTaskId = refreshed != null ? refreshed.getTaskid() : instInfo.getTaskid();
            org.flowengine.workflow.application.workflow.event.InstanceStartedEvent event =
                    org.flowengine.workflow.application.workflow.event.InstanceStartedEvent.builder()
                            .instId(instInfo.getInstId())
                            .procId(procInfo.getProcId())
                            .procKey(procInfo.getProcKey())
                            .starterId(loginName)
                            .firstStepId(firstStepId)
                            .firstStepName(firstStepName)
                            .firstTaskId(firstTaskId)
                            .assigneeUsers(assigneeUsers)
                            .emittedAt(LocalDateTime.now())
                            .build();
            applicationEventPublisher.publishEvent(event);
        } catch (Exception e) {
            log.warn("[启动-外部] 发布 InstanceStartedEvent 失败: instId={}, err={}",
                    instInfo.getInstId(), e.getMessage(), e);
        }

        // 8. 返回结果
        Map<String, Object> result = new HashMap<>();
        result.put("instId", instInfo.getInstId());
        result.put("procId", dto.getProcId());
        result.put("success", true);
        result.put("message", "流程启动成功");
        result.put("processInstanceId", processInstance != null ? processInstance.getId() : null);

        log.info("外部系统启动流程成功: instId={}", instInfo.getInstId());
        return result;
    }

    /**
     * 20260717-清理：原 findFirstUserTaskId / findFirstUserTaskAfterStart 是 BPMN 静态扫描
     * 实现的"找到第一个 UserTask 节点"，但准确度不如 Flowable 实际产生的 active Task。
     * 现已统一改用 {@link WorkflowStartStepApplicationService#initStartStep} + Flowable API，
     * 不再需要 BPMN 扫描逻辑，保留可能引入误判的工具方法已无价值。
     */

    /**
     * 获取外部申请步骤
     * 解析Flowable模型JSON获取第一个步骤信息
     */
    public ExternalApplyDTO getApplyStep(String procId) {
        log.info("获取外部申请步骤: procId={}", procId);

        // 1. 验证流程存在
        ProcInfoPO procInfo = procInfoMapper.selectByProcId(procId);
        if (procInfo == null) {
            throw new WorkflowBusinessException("流程不存在");
        }

        // 2. 获取模型
        ModelPO model = modelMapper.selectByModelId(procInfo.getModelid());
        if (model == null) {
            throw new WorkflowBusinessException("流程模型不存在");
        }

        // 3. 构建返回结果
        ExternalApplyDTO dto = new ExternalApplyDTO();
        dto.setProcId(procId);
        dto.setProcName(procInfo.getName());
        dto.setModelId(procInfo.getModelid());
        dto.setCategoryId(String.valueOf(procInfo.getCateid()));

        // 4. 解析模型JSON获取第一个步骤信息
        try {
            if (model.getModelEditorJson() != null && !model.getModelEditorJson().isEmpty()) {
                Map<String, Object> modelJson = parseModelJson(model.getModelEditorJson());
                if (modelJson != null) {
                    // 获取流程定义信息
                    Map<String, Object> process = (Map<String, Object>) modelJson.get("process");
                    if (process != null) {
                        // 获取开始节点后的第一个用户任务
                        Map<String, Object> startEvent = findStartEvent(process);
                        if (startEvent != null) {
                            Object outgoing = startEvent.get("outgoingFlows");
                            if (outgoing instanceof List && !((List<?>) outgoing).isEmpty()) {
                                Map<String, Object> firstFlow = (Map<String, Object>) ((List<?>) outgoing).get(0);
                                String targetRef = (String) firstFlow.get("targetRef");
                                if (targetRef != null && process.containsKey("flowElements")) {
                                    List<Map<String, Object>> flowElements = (List<Map<String, Object>>) process.get("flowElements");
                                    for (Map<String, Object> element : flowElements) {
                                        String elementId = (String) element.get("id");
                                        if (targetRef.equals(elementId)) {
                                            String elementType = (String) element.get("elementType");
                                            if ("userTask".equals(elementType) || "UserTask".equals(element.get("$type"))) {
                                                dto.setFirstStepId(elementId);
                                                dto.setFirstStepName((String) element.get("name"));
                                                dto.setFirstStepAssignee((String) element.get("assignee"));

                                                // 获取表单Key
                                                Object forms = element.get("formKey");
                                                if (forms != null) {
                                                    dto.setFormKey(forms.toString());
                                                }

                                                // 获取会签设置
                                                Object multiInstance = element.get("multiInstanceLoopCharacteristics");
                                                if (multiInstance != null) {
                                                    Map<String, Object> mi = (Map<String, Object>) multiInstance;
                                                    dto.setMultiInstance(true);
                                                    dto.setMultiInstanceType((String) mi.get("completionCondition"));
                                                }
                                                break;
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.warn("解析模型JSON失败: {}", e.getMessage());
        }

        // 5. 如果解析失败，使用默认值
        if (dto.getFirstStepId() == null) {
            dto.setFirstStepId("start");
            dto.setFirstStepName("开始");
        }

        return dto;
    }

    /**
     * 解析模型JSON字符串为Map
     */
    @SuppressWarnings("unchecked")
    private Map<String, Object> parseModelJson(String jsonStr) {
        try {
            Object mapper = new com.fasterxml.jackson.databind.ObjectMapper().readValue(jsonStr, Object.class);
            return (Map<String, Object>) mapper;
        } catch (Exception e) {
            log.warn("JSON解析失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 查找开始事件节点
     */
    @SuppressWarnings("unchecked")
    private Map<String, Object> findStartEvent(Map<String, Object> process) {
        List<Map<String, Object>> flowElements = (List<Map<String, Object>>) process.get("flowElements");
        if (flowElements == null) return null;

        for (Map<String, Object> element : flowElements) {
            String type = (String) element.get("$type");
            if ("StartEvent".equals(type) || "startEvent".equals(type)) {
                return element;
            }
        }
        return null;
    }

    /**
     * 外部提交表单数据
     * 对应 flowsvc 的表单提交功能
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> submitForm(ExternalStartDTO dto) {
        log.info("外部提交表单: procId={}, loginName={}, businessKey={}",
                dto.getProcId(), dto.getLoginName(), dto.getBusinessKey());

        // 1. 验证外部鉴权（20261017-R2B R2-040：apiKey 由可选改为必填，无有效 apiKey 拒绝，堵住可绕过入口）
        if (dto.getApiKey() == null || dto.getApiKey().isBlank()) {
            throw new WorkflowBusinessException("APIKey不能为空");
        }
        validateApiKey(dto.getApiKey());

        // 2. 验证流程存在
        ProcInfoPO procInfo = procInfoMapper.selectByProcId(dto.getProcId());
        if (procInfo == null) {
            throw new WorkflowBusinessException("流程不存在");
        }

        // 3. 查找流程实例
        InstInfoPO instInfo = null;
        if (dto.getBusinessKey() != null && !dto.getBusinessKey().isEmpty()) {
            instInfo = instInfoMapper.selectByBusinessKey(dto.getBusinessKey());
        }
        if (instInfo == null && dto.getInstId() != null && !dto.getInstId().isEmpty()) {
            instInfo = instInfoMapper.selectByInstId(dto.getInstId());
        }

        // 3. 保存表单数据（这里可以扩展为保存到具体的业务表）
        // 目前只保存流程实例和表单变量的关联
        if (instInfo != null) {
            // 更新表单变量
            if (dto.getVariables() != null && !dto.getVariables().isEmpty()) {
                for (Map.Entry<String, Object> entry : dto.getVariables().entrySet()) {
                    try {
                        flowableEngineService.setVariable(
                                instInfo.getInstId(),
                                entry.getKey(),
                                entry.getValue()
                        );
                    } catch (Exception e) {
                        log.warn("保存表单变量失败: {} = {}", entry.getKey(), e.getMessage());
                    }
                }
            }

            // 更新流程状态为执行中
            instInfoMapper.updateStatus(instInfo.getInstId(), 2);
        }

        // 4. 返回结果
        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("message", "提交成功");
        result.put("instId", instInfo != null ? instInfo.getInstId() : null);
        result.put("procId", dto.getProcId());

        log.info("外部提交表单成功: instId={}", instInfo != null ? instInfo.getInstId() : "N/A");
        return result;
    }

    /**
     * 外部提交表单数据（带流程启动）
     * 先启动流程，再提交表单数据
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> submitWithStart(ExternalStartDTO dto) {
        log.info("外部提交表单(带启动): procId={}, loginName={}",
                dto.getProcId(), dto.getLoginName());

        // 1. 启动流程
        Map<String, Object> startResult = startProcess(dto);

        // 2. 提交表单数据
        dto.setInstId((String) startResult.get("instId"));
        return submitForm(dto);
    }

    // ==================== 待补充功能 ====================

    /**
     * 获取外部系统配置
     * 对应 flowsvc 的 /flow/external/config/get
     */
    public ExternalConfigVO getConfig(String system) {
        log.info("获取外部系统配置: system={}", system);
        ExternalConfigPO config = externalConfigMapper.selectBySystem(system);
        if (config == null) {
            throw new WorkflowBusinessException("外部系统配置不存在: " + system);
        }
        ExternalConfigVO vo = WorkflowPOConverter.INSTANCE.toExternalConfigVO(config);
        vo.setApiKey(null);
        return vo;
    }

    /**
     * 保存外部系统配置
     * 对应 flowsvc 的 /flow/external/config/save
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveConfig(ExternalConfigDTO dto) {
        log.info("保存外部系统配置: system={}", dto.getExternalSystem());

        ExternalConfigPO po = new ExternalConfigPO();
        po.setConfigId(dto.getConfigId() != null && !dto.getConfigId().isEmpty()
                ? dto.getConfigId() : UUID.randomUUID().toString());
        po.setExternalSystem(dto.getExternalSystem());
        po.setApiKey(dto.getApiKey());
        po.setSecretKey(dto.getSecretKey());
        po.setCallbackUrl(dto.getCallbackUrl());
        po.setStatus(dto.getStatus() != null ? dto.getStatus() : 1);
        po.setDescription(dto.getDescription());
        po.setEnabled(1);

        if (dto.getCreateTime() != null) {
            po.setCreateTime(dto.getCreateTime());
        } else {
            po.setCreateTime(LocalDateTime.now());
        }
        if (dto.getUpdateTime() != null) {
            po.setUpdateTime(dto.getUpdateTime());
        }
        po.setDelFlag(dto.getDelFlag() != null ? dto.getDelFlag() : 0);

        // 根据 configId 判断是更新还是插入
        if (dto.getConfigId() != null && !dto.getConfigId().isEmpty()) {
            externalConfigMapper.updateById(po);
        } else {
            externalConfigMapper.insert(po);
        }
    }

    /**
     * 保存外部系统配置（保留PO版本，内部使用）
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveConfig(ExternalConfigPO config) {
        log.info("保存外部系统配置: system={}", config.getExternalSystem());

        if (config.getConfigId() == null || config.getConfigId().isEmpty()) {
            config.setConfigId(UUID.randomUUID().toString());
            config.setCreateTime(LocalDateTime.now());
            externalConfigMapper.insert(config);
        } else {
            config.setUpdateTime(LocalDateTime.now());
            externalConfigMapper.updateById(config);
        }
    }

    /**
     * 删除外部系统配置
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteConfig(String configId) {
        log.info("删除外部系统配置: configId={}", configId);
        externalConfigMapper.deleteById(configId);
    }

    /**
     * 校验外部请求签名。
     * 签名算法：SHA-256(apiKey + "|" + timestamp + "|" + nonce + "|" + secretKey)
     */
    public void validateSignedRequest(String apiKey, String timestamp, String nonce, String signature) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new WorkflowBusinessException("APIKey不能为空");
        }
        ExternalConfigPO config = validateApiKey(apiKey);

        if (signature == null || signature.isBlank()) {
            return;
        }
        if (timestamp == null || timestamp.isBlank() || nonce == null || nonce.isBlank()) {
            throw new WorkflowBusinessException("签名参数不完整");
        }

        String secretKey = config.getSecretKey();
        if (secretKey == null || secretKey.isBlank()) {
            throw new WorkflowBusinessException("外部系统未配置secretKey");
        }

        String expected = sha256Hex(apiKey + "|" + timestamp + "|" + nonce + "|" + secretKey);
        if (!expected.equalsIgnoreCase(signature)) {
            throw new WorkflowBusinessException("签名校验失败");
        }
    }

    private String sha256Hex(String content) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(content.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new WorkflowBusinessException("签名计算失败");
        }
    }

    /**
     * 验证APIKey
     */
    public ExternalConfigPO validateApiKey(String apiKey) {
        log.info("验证APIKey: {}", apiKey != null ? "***" : "null");
        ExternalConfigPO config = externalConfigMapper.selectByApiKey(apiKey);
        if (config == null) {
            throw new WorkflowBusinessException("无效的APIKey");
        }
        if (config.getEnabled() != 1) {
            throw new WorkflowBusinessException("外部系统配置已禁用");
        }
        return config;
    }

    /**
     * 外部查询流程实例
     * 对应 flowsvc 的 /flow/external/use/queryInst
     */
    public Map<String, Object> queryInst(String apiKey, String instId) {
        log.info("外部查询流程实例: instId={}", instId);

        // 1. 验证APIKey
        ExternalConfigPO config = validateApiKey(apiKey);

        // 2. 校验该外部系统是否具备访问当前流程实例所属流程的权限
        InstInfoPO instInfo = instInfoMapper.selectByInstId(instId);
        if (instInfo == null) {
            throw new WorkflowBusinessException("流程实例不存在");
        }
        validateProcAccess(config, instInfo.getProcId());

        // 3. 构建返回结果
        return buildInstResult(instInfo);
    }

    /**
     * 无 APIKey 查询实例（旧 external 兼容）
     */
    public Map<String, Object> queryInstWithoutApiKey(String instId) {
        // 对齐说明：旧 external 查询不强制 APIKey，此方法用于兼容旧调用路径。
        InstInfoPO instInfo = instInfoMapper.selectByInstId(instId);
        if (instInfo == null) {
            throw new WorkflowBusinessException("流程实例不存在");
        }
        return buildInstResult(instInfo);
    }

    /**
     * 按业务流水号查询流程实例（旧 external business/query 兼容）
     */
    public Map<String, Object> queryInstByBusinessKey(String businessKey) {
        if (businessKey == null || businessKey.isBlank()) {
            return null;
        }
        InstInfoPO instInfo = instInfoMapper.selectByBusinessKey(businessKey);
        if (instInfo == null) {
            return null;
        }

        // 对齐说明：旧 /business/query 返回的是“可继续打开的表单上下文”，
        // 这里按旧语义返回 procId/stepId/formId/nodeTableJson/formContent 等核心字段，
        // 而不是仅返回实例摘要。
        ExternalApplyDTO apply = getApplyStep(instInfo.getProcId());
        Map<String, Object> result = new HashMap<>();
        result.put("busNo", businessKey);
        result.put("procId", instInfo.getProcId());
        result.put("instId", instInfo.getInstId());
        result.put("stepId", apply.getFirstStepId());
        result.put("stepName", apply.getFirstStepName());
        result.put("formId", apply.getFormKey());
        result.put("formVersion", "");
        result.put("nodeTableJson", apply.getNodeTableJson());
        result.put("formContent", apply.getFormContent() != null ? apply.getFormContent() : "{}");
        result.put("token", "guest-token");
        return result;
    }


    /**
     * 外部查询流程实例列表
     */
    public List<Map<String, Object>> queryInstList(String apiKey, String procId, int page, int size) {
        log.info("外部查询流程实例列表: apiKey={}, procId={}", "***", procId);

        // 1. 验证APIKey
        ExternalConfigPO config = validateApiKey(apiKey);

        // 2. 查询实例列表
        List<InstInfoPO> list = instInfoMapper.selectByProcIdWithPage(procId, page * size, size);

        // 3. 仅返回该外部系统允许访问的流程实例，避免越权读取
        return list.stream()
                .filter(instInfo -> hasProcAccess(config, instInfo.getProcId()))
                .map(this::buildInstResult).toList();
    }

    /**
     * 无 APIKey 查询实例列表（旧 external 兼容）
     */
    public List<Map<String, Object>> queryInstListWithoutApiKey(String procId, int page, int size) {
        // 对齐说明：旧 external 列表查询可无 apiKey，兼容模式下不做外部系统授权过滤。
        List<InstInfoPO> list = instInfoMapper.selectByProcIdWithPage(procId, page * size, size);
        return list.stream().map(this::buildInstResult).toList();
    }

    /**
     * 按配置校验流程访问权限。
     * 约定：allowedProcIds 为空表示不限制；有值时必须命中。
     */
    private void validateProcAccess(ExternalConfigPO config, String procId) {
        if (!hasProcAccess(config, procId)) {
            throw new WorkflowBusinessException("当前外部系统未授权访问该流程");
        }
    }

    /**
     * 判断外部系统是否具备指定流程访问权限。
     */
    private boolean hasProcAccess(ExternalConfigPO config, String procId) {
        if (config == null) {
            return false;
        }
        if (procId == null || procId.isBlank()) {
            return false;
        }

        String allowedProcIds = config.getAllowedProcIds();
        if (allowedProcIds == null || allowedProcIds.isBlank()) {
            return true;
        }

        String normalized = allowedProcIds.trim();
        if (normalized.startsWith("[") && normalized.endsWith("]")) {
            normalized = normalized.substring(1, normalized.length() - 1);
        }

        String[] candidates = normalized.split(",");
        for (String candidate : candidates) {
            String id = candidate.trim();
            if (id.startsWith("\"") && id.endsWith("\"") && id.length() >= 2) {
                id = id.substring(1, id.length() - 1);
            }
            if (procId.equals(id)) {
                return true;
            }
        }
        return false;
    }

    private String getStatusText(Integer status) {
        if (status == null) return "未知";
        return switch (status) {
            case 1 -> "申请";
            case 2 -> "执行中";
            case 3 -> "已办结";
            case 4 -> "已撤销";
            default -> "未知";
        };
    }

    private Map<String, Object> buildInstResult(InstInfoPO instInfo) {
        Map<String, Object> result = new HashMap<>();
        result.put("instId", instInfo.getInstId());
        result.put("procId", instInfo.getProcId());
        result.put("name", instInfo.getName());
        result.put("status", instInfo.getStatus());
        result.put("statusText", getStatusText(instInfo.getStatus()));
        result.put("starter", instInfo.getStarter());
        result.put("startTime", instInfo.getStartime());
        result.put("businessKey", instInfo.getBusinessKey());
        result.put("businessType", instInfo.getBusinessType());
        result.put("currentStepName", instInfo.getCurrentStepName());
        return result;
    }
}
