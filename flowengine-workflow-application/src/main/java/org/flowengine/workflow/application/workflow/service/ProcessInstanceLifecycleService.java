package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.definition.SerialNumberApplicationService;
import org.flowengine.workflow.application.workflow.dto.ProcessInstanceCreateDTO;
import org.flowengine.workflow.application.workflow.dto.StartStepInitContext;
import org.flowengine.workflow.application.workflow.dto.ProcessInstanceVO;
import org.flowengine.workflow.application.workflow.enums.StartMode;
import org.flowengine.workflow.application.workflow.enums.TriggerScene;
import org.flowengine.workflow.application.workflow.event.InstanceStartedEvent;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.model.instance.ProcessInstance;
import org.flowengine.workflow.domain.model.instance.ProcessInstanceStatusEnum;
import org.flowengine.workflow.domain.repository.ProcessInstanceRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.domain.service.WorkflowErrorCode;
import org.flowengine.workflow.domain.model.definition.ProcInfo;
import org.flowengine.workflow.domain.model.definition.WorkflowModel;
import org.flowengine.workflow.domain.repository.ProcInfoRepository;
import org.flowengine.workflow.domain.repository.WorkflowModelRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 流程实例生命周期服务
 * 负责流程实例的启动、挂起、激活、终止等生命周期管理
 * 
 * 开发时间：2026-09-05
 * 作者：陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProcessInstanceLifecycleService {

    private final ProcessInstanceRepository processInstanceRepository;
    private final FlowableEngineGateway flowableEngineGateway;
    private final ApplicationEventPublisher applicationEventPublisher;
    private final WorkflowStartStepApplicationService workflowStartStepApplicationService;
    private final ProcessOperateLogService processOperateLogService;
    // 终止/取消时冻结运行时快照
    private final ProcessInstanceSnapshotService processInstanceSnapshotService;
    /** 只传 procId 的旧链接按模型 ID 反查 model_key，避免 Flowable 拿到空 key（AD-002 第十三批：端口化，薄委托 WorkflowModelMapper#selectById） */
    private final WorkflowModelRepository workflowModelRepository;
    /**
     * 发起页传的 procId 是模型主键（flow.id），不是 Flowable 定义 ID。
     * 必须按 procKey 回查 fe_wf_proc_info 最新部署行，把 proc_id / modelid / 版本号落成正确值，
     * 否则详情页解析不出版本号，整页报「无法确定应加载哪个版本的配置」。
     * AD-002 第十三批：端口化，findLatestByKey 口径逐字沿用 ProcInfoMapper#selectLatestByKey。
     */
    private final ProcInfoRepository procInfoRepository;

    /** 工作名称表达式运行时求值（「更多→名称」配置的表达式在发起时生效） */
    private final WorkNameEvaluationService workNameEvaluationService;
    /** 流水号统一走编号配置生成（各发起路径共用） */
    private final SerialNumberApplicationService serialNumberApplicationService;

    /**
     * 启动流程实例
     *
     * @param dto 启动参数
     * @param userId 发起人
     * @return 流程实例视图
     */
    @Transactional(rollbackFor = Exception.class)
    public ProcessInstanceVO start(ProcessInstanceCreateDTO dto, String userId) {
        // 引擎启动、首步初始化、启动快照都强依赖 procKey；缺 key 时引擎只会抛笼统异常，
        // 不如在这里折算清楚并给出可诊断的提示。
        String procKey = resolveProcKey(dto);
        if (procKey == null || procKey.isBlank()) {
            throw new WorkflowBusinessException("缺少流程定义Key（procKey），无法发起流程");
        }
        log.info("启动流程实例: procKey={}, procId={}, title={}, userId={}",
                procKey, dto.getProcId(), dto.getTitle(), userId);

        // 规范化流程定义信息。
        // 发起页（/workflow/start）只把模型主键当作 procId 传过来，incident 现场数据即
        // proc_id=2084543768862633985、modelid 为空。而 fe_wf_inst_info.proc_id 约定存
        // Flowable 定义 ID（{key}:{version}:{deploymentId}），详情页与快照都靠它解析版本号，
        // 存成模型主键后必然报「无法确定应加载哪个版本的配置」。
        // 这里以 procKey 为准回查最新部署行：Flowable 按 key 启动用的也是这一版，两边口径天然一致。
        ProcInfo latestProc = procInfoRepository.findLatestByKey(procKey);
        String resolvedProcId = latestProc != null && latestProc.getProcId() != null
                && !latestProc.getProcId().isBlank() ? latestProc.getProcId() : dto.getProcId();
        String modelId = latestProc != null && latestProc.getModelid() != null
                && !latestProc.getModelid().isBlank() ? latestProc.getModelid() : null;
        Integer procVersion = latestProc != null && latestProc.getVersion() != null
                ? latestProc.getVersion() : ProcIdVersionResolver.parseFromProcId(resolvedProcId);
        if (latestProc == null) {
            // procId 还是模型主键（纯数字）说明流程从未部署过，此时既拿不到 Flowable 定义 ID，
            // 也无法确定版本，硬发起只会再写出脏数据，直接拦下并给可诊断的提示。
            if (dto.getProcId() != null && dto.getProcId().trim().matches("\\d+")) {
                throw new WorkflowBusinessException("流程尚未部署，无法发起：" + procKey);
            }
            log.warn("按 procKey 未查到已部署定义，procId 原样落库: procKey={}, procId={}", procKey, resolvedProcId);
        }

        LocalDateTime now = LocalDateTime.now();
        String instId = UUID.randomUUID().toString().replace("-", "");

        // 流水号统一走编号配置生成（键=模型主键，与编号配置保存键一致），
        // 替代「SN」+毫秒占位号，保证详情、标题 {RUN} 同源且不跳号
        var serialModel = workflowModelRepository.findByModelKey(procKey).orElse(null);
        String serialKey = serialModel != null && serialModel.getId() != null
                ? String.valueOf(serialModel.getId()) : modelId;

        // 领域模型有两套同义字段：processDefinition* 给 VO 用，proc* 才是仓储入库读取的字段。
        // 原先只设了前者且没生成 id，导致 inst_id 落空、proc_key/proc_id 落空串、
        // delete_status 为 null 触发拆箱 NPE，发起接口必然 500。
        ProcessInstance instance = ProcessInstance.builder()
                .id(instId)
                .processDefinitionKey(procKey)
                .processDefinitionId(resolvedProcId)
                .procKey(procKey)
                .procId(resolvedProcId)
                .businessKey(dto.getBusinessKey())
                .businessType(dto.getBusinessType())
                .name(dto.getTitle())
                .startUserId(userId)
                .starter(userId)
                .urgency(dto.getUrgency() != null ? dto.getUrgency() : "general")
                .status(ProcessInstance.STATUS_RUNNING)
                .startTime(now)
                .startime(now)
                .updateTime(now)
                .sn(serialNumberApplicationService.generateSerialNumber(serialKey, instId))
                .holdUpStatus(0)
                .timeOutStatus(0)
                .deleteStatus(0)
                .build();

        // 保存流程实例
        instance = processInstanceRepository.save(instance);

        // 启动 Flowable 流程实例
        try {
            Map<String, Object> variables = dto.getVariables() != null ? dto.getVariables() : new HashMap<>();
            variables.put("instId", instance.getId());
            variables.put("starter", userId);

            flowableEngineGateway.startProcessInstance(procKey, instance.getId(), variables);
        } catch (Exception e) {
            log.error("Flowable 流程实例启动失败: instId={}, error={}", instance.getId(), e.getMessage(), e);
            // 即使 Flowable 启动失败，业务实例已保存，通过定时任务清理
            throw new WorkflowBusinessException("流程实例启动失败: " + e.getMessage(), e);
        }

        // 初始化第一个步骤
        Set<String> assigneeUsers = new HashSet<>();
        try {
            StartStepInitContext stepCtx =
                    StartStepInitContext.builder()
                            .instId(instance.getId())
                            .procId(resolvedProcId)
                            .procKey(procKey)
                            .starterId(userId)
                            .startMode(StartMode.MANUAL_START)
                            .triggerScene(TriggerScene.FRONTEND_BUTTON)
                            .variables(dto.getVariables())
                            // 把版本与模型主键一起带下去，
                            // updateInstInfoCurrentStep 会回填 fe_wf_inst_info 的 modelid / proc_version，
                            // step_sign_user 也靠它们锁到启动时的版本。
                            .procVersion(procVersion)
                            .modelId(modelId)
                            .build();

            WorkflowStartStepApplicationService.StartStepResult stepResult =
                    workflowStartStepApplicationService.initStartStep(stepCtx);

            // 首个步骤初始化失败时必须让本次启动失败。
            // 为什么：继续走下去会提交一个"已启动但零待办"的实例，流程静默卡死，
            // 发起人看到的是成功提示，却永远等不到第一个审批，界面上也查不出原因。
            // 抛异常让本方法所在事务回滚，Flowable 与业务表一起撤销，用户重试即可。
            if (stepResult != null && stepResult.isFailed()) {
                log.error("初始化第一个步骤失败，启动回滚: instId={}, reason={}",
                        instance.getId(), stepResult.getFailureReason());
                throw new WorkflowBusinessException(
                        "流程启动失败：" + stepResult.getFailureReason());
            }

            if (stepResult != null && stepResult.getAssigneeUsers() != null) {
                assigneeUsers.addAll(stepResult.getAssigneeUsers());
            }

            // 兜底：至少包含发起人
            if (assigneeUsers.isEmpty()) {
                assigneeUsers.add(userId);
            }
        } catch (Exception e) {
            if (e instanceof WorkflowBusinessException wbe && !wbe.isContractFailure()) {
                // P1-09：上面主动抛出的启动失败语义，原样上抛触发回滚，不再降级为"只有发起人有待办"。
                throw wbe;
            } else {
                log.warn("初始化第一个步骤失败: instId={}, error={}", instance.getId(), e.getMessage(), e);
                assigneeUsers.add(userId);
            }
        }

        // 求值工作名称表达式。必须在首步骤初始化之后：
        // {FTN} 依赖 initStartStep 回填的 current_step_name。未配置表达式时内部直接返回，
        // 实例名保持发起人标题；与发起同事务，求值失败整体回滚，{N} 编号不产生空号。
        workNameEvaluationService.applyOnStart(instance.getId(), userId);

        // 发布启动事件
        try {
            InstanceStartedEvent event = InstanceStartedEvent.builder()
                    .instId(instance.getId())
                    .procId(resolvedProcId)
                    .procKey(procKey)
                    .starterId(userId)
                    .assigneeUsers(assigneeUsers)
                    .emittedAt(LocalDateTime.now())
                    .build();
            applicationEventPublisher.publishEvent(event);
        } catch (Exception e) {
            log.warn("发布启动事件失败: instId={}, error={}", instance.getId(), e.getMessage());
        }

        // 记录操作日志
        try {
            processOperateLogService.addInstOperateLog(
                    instance.getId(), null, null,
                    "START_PROCESS",
                    userId, userId,
                    "发起流程：" + (dto.getTitle() != null ? dto.getTitle() : procKey),
                    null, null, null,
                    String.format("{\"procKey\":\"%s\",\"title\":\"%s\"}",
                            procKey, dto.getTitle()));
        } catch (Exception e) {
            log.warn("记录操作日志失败: instId={}, error={}", instance.getId(), e.getMessage());
        }

        log.info("启动流程实例成功: instId={}", instance.getId());

        // save 返回的是由 PO 回转的领域对象，processDefinition*/startTime 这几项不会被回填，
        // 所以 VO 用本次启动的本地值，避免返回 null 让前端误判失败。
        return new ProcessInstanceVO(
                instance.getId(),
                instance.getName(),
                instance.getSn(),
                userId,
                null, // starterName
                resolvedProcId,
                procKey,
                instance.getName(),
                convertStatus(ProcessInstance.STATUS_RUNNING),
                instance.getHoldUpStatus(),
                instance.getTimeOutStatus(),
                instance.getUrgency(),
                instance.getBusinessKey(),
                instance.getBusinessType(),
                now,
                null,
                now
        );
    }

    /**
     * 折算流程定义 key。
     *
     * 为什么：使用帮助详情页的旧链接只带 definitionId（模型数字 ID），不带 procKey；
     * 直接把 null 交给引擎，用户看到的只会是一句笼统的 500。这里按三种输入统一兜底：
     * ① 显式 procKey；② 旧格式 procId「key:version:deploymentId」取冒号前的 key；
     * ③ 模型数字 ID 反查 fe_wf_model.model_key。
     */
    private String resolveProcKey(ProcessInstanceCreateDTO dto) {
        String procKey = dto.getProcKey();
        if (procKey != null && !procKey.isBlank()) {
            return procKey.trim();
        }
        String procId = dto.getProcId();
        if (procId == null || procId.isBlank()) {
            return null;
        }
        String trimmed = procId.trim();
        if (trimmed.contains(":")) {
            String head = trimmed.split(":", 2)[0];
            if (!head.isBlank()) {
                return head;
            }
        }
        try {
            WorkflowModel model = workflowModelRepository.findById(Long.parseLong(trimmed)).orElse(null);
            if (model != null && model.getModelKey() != null && !model.getModelKey().isBlank()) {
                log.info("按模型ID反查 procKey: procId={}, procKey={}", trimmed, model.getModelKey());
                return model.getModelKey();
            }
        } catch (NumberFormatException e) {
            log.warn("procId 不是模型数字ID，无法反查 procKey: procId={}", trimmed);
        } catch (Exception e) {
            log.warn("按模型ID反查 procKey 失败: procId={}, err={}", trimmed, e.getMessage());
        }
        return null;
    }

    /**
     * 挂起流程实例
     * 
     * @param instId 流程实例ID
     * @param userId 操作人
     */
    @Transactional(rollbackFor = Exception.class)
    public void suspend(String instId, String userId) {
        log.info("挂起流程实例: instId={}, userId={}", instId, userId);

        if (instId == null || instId.isBlank()) {
            throw new IllegalArgumentException(WorkflowErrorCode.FLOW_INST_CHANGE_URGENCY_ID_NULL.getMessage());
        }

        ProcessInstance instance = processInstanceRepository.findById(instId)
                .orElseThrow(() -> new WorkflowBusinessException(WorkflowErrorCode.FLOW_INST_NOT_EXIST.getMessage()));

        // 20261130-chenweihua：挂起是独立的 hold_up_status 列，不是 status 的一个取值。
        // 原实现调 instance.suspend() 写 status="SUSPENDED"，而 ProcessInstanceStatusEnum
        // 根本没有 SUSPENDED（枚举注释已明确「挂起不单独占一个状态码」），
        // 写库映射直接抛 IllegalArgumentException，事务回滚 → 挂起从来没成功过。
        if (instance.getHoldUpStatus() != null && instance.getHoldUpStatus() == 1) {
            log.warn("流程实例已挂起: instId={}", instId);
            throw new WorkflowBusinessException("流程实例已挂起");
        }
        if (instance.getDeleteStatus() != null && instance.getDeleteStatus() == 1) {
            throw new WorkflowBusinessException("流程已删除，无法挂起");
        }

        // 引擎侧要的是 procInstId，不是业务 instId。
        String procInstId = resolveProcInstId(instId);
        try {
            flowableEngineGateway.suspendProcessInstance(procInstId);
        } catch (Exception e) {
            // 业务冻结标记才是「不允许办理」的权威开关（写入守卫与提交守卫都读它）。
            // 引擎侧实例已结束/ID 失配时不能让管理员完全无法冻结流程，故降级为告警并继续落库。
            log.warn("引擎侧挂起失败，仍按业务冻结处理: instId={}, procInstId={}, err={}",
                    instId, procInstId, e.getMessage());
        }
        instance.setHoldUpStatus(1);
        instance.setUpdateTime(LocalDateTime.now());
        processInstanceRepository.update(instance);
        log.info("挂起流程实例成功: instId={}, procInstId={}, holdUpStatus=1", instId, procInstId);
    }

    /**
     * 激活流程实例
     * 
     * @param instId 流程实例ID
     * @param userId 操作人
     */
    @Transactional(rollbackFor = Exception.class)
    public void activate(String instId, String userId) {
        log.info("激活流程实例: instId={}, userId={}", instId, userId);

        if (instId == null || instId.isBlank()) {
            throw new IllegalArgumentException(WorkflowErrorCode.FLOW_INST_CHANGE_URGENCY_ID_NULL.getMessage());
        }

        ProcessInstance instance = processInstanceRepository.findById(instId)
                .orElseThrow(() -> new WorkflowBusinessException(WorkflowErrorCode.FLOW_INST_NOT_EXIST.getMessage()));

        if (instance.getDeleteStatus() != null && instance.getDeleteStatus() == 1) {
            throw new WorkflowBusinessException("流程已删除，无法激活，请先恢复流程");
        }

        // 20261130-chenweihua：与 suspend 对称，解冻只清 hold_up_status，
        // 不能把业务阶段 status 强行改回 RUNNING(2)（原本把 status=1 申请中的实例也改坏了）。
        String procInstId = resolveProcInstId(instId);
        try {
            flowableEngineGateway.activateProcessInstance(procInstId);
        } catch (Exception e) {
            log.warn("引擎侧激活失败，仍按业务解冻处理: instId={}, procInstId={}, err={}",
                    instId, procInstId, e.getMessage());
        }
        instance.setHoldUpStatus(0);
        instance.setUpdateTime(LocalDateTime.now());
        processInstanceRepository.update(instance);
        log.info("激活流程实例成功: instId={}, procInstId={}, holdUpStatus=0", instId, procInstId);
    }

    /**
     * 终止流程实例
     * 
     * @param instId 流程实例ID
     * @param stepId 步骤ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void terminate(String instId, String stepId) {
        log.info("终止流程实例: instId={}, stepId={}", instId, stepId);

        ProcessInstance instance = processInstanceRepository.findById(instId)
                .orElseThrow(() -> new WorkflowBusinessException("流程实例不存在 " + instId));

        // 引擎侧终止是业务状态推进的前置条件。
        // 原实现只改业务表 status，不碰 Flowable，结果引擎里实例仍在跑、待办照常派发，
        // 业务表却显示"已终止"——两边状态分裂，操作人以为流程停了其实没停。
        // 现在引擎终止失败即抛异常回滚，绝不提交业务状态。
        stopInEngineIfRunning(instId, "流程终止");

        instance.setStatus(ProcessInstance.STATUS_TERMINATED);
        instance.setEndTime(LocalDateTime.now());
        // 20261130-chenweihua：终止是终态，冻结标记一并清掉，避免详情页同时显示「已终止」和「已冻结」
        instance.setHoldUpStatus(0);
        instance.setUpdateTime(LocalDateTime.now());
        processInstanceRepository.update(instance);
        // 管理员终止也是终态，冻结运行时快照。
        // 必须在 update 之后——快照要靠刚写进去的 status=9 才能走「已结束」分支。
        processInstanceSnapshotService.persistEndSnapshot(instId);
        log.info("终止流程实例成功: instId={}, status={}", instId, ProcessInstance.STATUS_TERMINATED);
    }

    /**
     * 08）：仅当实例在引擎中仍处于运行态时才调引擎终止。
     *
     * <p>为什么先判断再终止：已办结的实例在 {@code ACT_RU_*} 里已经不存在，
     * 直接调 {@code deleteProcessInstance} 引擎会抛"实例不存在"，把一次本该成功的
     * 幂等操作变成报错。而"引擎里跑着但删不掉"是真正的故障，必须暴露而不是吞掉。
     *
     * <p><b> 自审修正：这里的 instId 必须先折算成引擎 procInstId。</b>
     * 启动时传给 Flowable 的是 businessKey，Flowable 自分配的 {@code ID_} 与之不相等
     * （实测：{@code ID_ = inst_id} 命中 0 行、{@code BUSINESS_KEY_ = inst_id} 命中全部）。
     * 原实现直接拿 instId 判定，结果 {@code isInstanceRunningInEngine} 恒为 false，
     * 引擎终止<b>一次都没执行过</b>，还会打印"实例已结束跳过终止"这种把「查错 ID」
     * 伪装成「幂等跳过」的误导性日志 —— 比不修更糟，会把排查者带偏。
     */
    private void stopInEngineIfRunning(String instId, String reason) {
        String procInstId = resolveProcInstId(instId);
        boolean running;
        try {
            running = flowableEngineGateway.isInstanceRunningInEngine(procInstId);
        } catch (Exception e) {
            // 查不到引擎状态时不能假设"不用终止"，否则又回到状态分裂。
            log.error("查询引擎实例状态失败: instId={}, procInstId={}", instId, procInstId, e);
            throw new WorkflowBusinessException("查询流程运行状态失败: " + e.getMessage(), e);
        }
        if (!running) {
            log.info("实例在引擎中已结束，跳过引擎终止: instId={}, procInstId={}", instId, procInstId);
            return;
        }
        try {
            flowableEngineGateway.stopProcessInstance(procInstId, reason);
        } catch (Exception e) {
            log.error("引擎终止流程实例失败: instId={}, procInstId={}", instId, procInstId, e);
            throw new WorkflowBusinessException("终止流程失败: " + e.getMessage(), e);
        }
    }

    /**
     * 业务 instId → 引擎 procInstId 的折算。
     *
     * <p>20261130-chenweihua：反查异常不能再吞掉后回退业务 instId——引擎 ID_ 与
     * businessKey 本就不同，回退会让后续运行态判定恒为 false，表现为「终止成功但没停」。
     * 查不到实例（引擎侧已结束/已清理）仍回退原值，由运行态查询给出「未运行」结论；
     * 真正查询异常则抛出，交上层按失败处理。</p>
     */
    private String resolveProcInstId(String instId) {
        try {
            String real = flowableEngineGateway.findProcInstIdByBusinessKey(instId);
            if (real != null && !real.isBlank()) {
                return real;
            }
            log.warn("按 businessKey 未反查到引擎实例ID，按原值继续: instId={}", instId);
            return instId;
        } catch (Exception e) {
            log.error("反查引擎流程实例ID失败: instId={}, err={}", instId, e.getMessage(), e);
            throw new WorkflowBusinessException("查询流程运行状态失败: " + e.getMessage(), e);
        }
    }

    /**
     * 取消流程实例
     * 
     * @param instId 流程实例ID
     * @param reason 取消原因
     * @param userId 操作人
     */
    @Transactional(rollbackFor = Exception.class)
    public void cancel(String instId, String reason, String userId) {
        log.info("取消流程实例: instId={}, reason={}, userId={}", instId, reason, userId);

        ProcessInstance instance = processInstanceRepository.findById(instId)
                .orElseThrow(() -> new WorkflowBusinessException("流程实例不存在 " + instId));

        // 补正同源缺陷）：取消在引擎侧是 deleteProcessInstance，
        // 同样只认 procInstId；原实现直传 instId，引擎必然抛「找不到实例」。
        flowableEngineGateway.deleteProcessInstance(resolveProcInstId(instId), reason);

        instance.cancel(reason, userId);
        processInstanceRepository.update(instance);
        // 取消同样冻结运行时快照（status=4 已是终态）
        processInstanceSnapshotService.persistEndSnapshot(instId);

        log.info("取消流程实例成功: instId={}", instId);
    }

    /**
     * 重启流程实例
     * 
     * @param instId 流程实例ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void restart(String instId) {
        log.info("重启流程实例: instId={}", instId);

        if (instId == null || instId.isBlank()) {
            throw new IllegalArgumentException(WorkflowErrorCode.FLOW_INST_CHANGE_URGENCY_ID_NULL.getMessage());
        }

        ProcessInstance instance = processInstanceRepository.findById(instId)
                .orElseThrow(() -> new WorkflowBusinessException(WorkflowErrorCode.FLOW_INST_NOT_EXIST.getMessage()));

        // 20261201-chenweihua：读路径 fromDbCode(9) 返回数字串 "9"，领域常量却是
        // "TERMINATED"，直接 equals 恒为 false，恢复接口一次都没成功过。统一经枚举
        // 映射后比较，兼容历史数据里英文语义名与数字串两种写法。
        Integer currentCode = ProcessInstanceStatusEnum.toDbCode(instance.getStatus());
        if (!Integer.valueOf(ProcessInstanceStatusEnum.TERMINATED.getDbCode()).equals(currentCode)) {
            throw new WorkflowBusinessException("当前流程实例状态不是已终止，无法重启");
        }

        // 20261130-chenweihua：重启 = 业务状态回到进行中 + 解冻，统一走领域方法。
        // 注意终止时引擎侧已 deleteProcessInstance 物理删除运行时实例与待办，这里只回退
        // 业务表标记，不会重建引擎实例；管理员恢复的是“可重新发起”的业务状态。
        // 原来靠 activate() 改 status、再手动清 hold_up_status；activate 已修正为只清冻结标记，
        // 必须显式用 restart() 才能把终止态改回进行中，否则重启后流程仍是 9=已终止。
        instance.restart();
        processInstanceRepository.update(instance);
        log.info("重启流程实例成功: instId={}", instId);
    }

    /**
     * 转换状态为整型
     * 
     * @param status 状态字符串
     * @return 状态整型
     */
    private Integer convertStatus(String status) {
        if (status == null) return null;
        return switch (status) {
            case ProcessInstance.STATUS_RUNNING -> 1;
            case ProcessInstance.STATUS_COMPLETED -> 2;
            case ProcessInstance.STATUS_CANCELLED -> 0;
            case ProcessInstance.STATUS_SUSPENDED -> 3;
            case ProcessInstance.STATUS_TERMINATED -> 9;
            default -> null;
        };
    }

    /**
     * 获取 Flowable 引擎网关（供外部调用）
     *
     * <p> 第 6 批：由返回 infrastructure 的 {@code FlowableEngineService}
     * 收敛为 domain 端口 {@link FlowableEngineGateway}——原方法会让调用方（application/api）
     * 直接依赖 infrastructure 类型，违反 R4/R5。
     *
     * @return Flowable 引擎网关（domain 端口）
     */
    public FlowableEngineGateway getFlowableEngineGateway() {
        return flowableEngineGateway;
    }

    /**
     * 逻辑删除流程实例（兼容 /process/deleteLogic）
     *
     * @param instId 流程实例ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteLogic(String instId) {
        log.info("逻辑删除流程实例（兼容 /process/deleteLogic）: instId={}", instId);

        // 20261130-chenweihua：这条兼容接口原先只写 delete_status=1，引擎实例仍在跑、
        // 待办继续派发，和监控页「删除」语义不一致；统一委托给 deleteProcessInst，
        // 由它按 businessKey 反查 procInstId 并挂起引擎，恢复时才能靠 activate 继续办理。
        // 同类内部调用不另开事务，外层 @Transactional 已覆盖整段。
        deleteProcessInst(instId, "deleteLogic（兼容接口）", null);
    }

    /**
     * 删除流程实例（逻辑删除）
     * 
     * @param instId 流程实例ID
     * @param reason 删除原因
     * @param operatorId 操作人ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteProcessInst(String instId, String reason, String operatorId) {
        log.info("删除流程实例（逻辑删除）: instId={}, reason={}, operatorId={}", instId, reason, operatorId);

        if (instId == null || instId.isBlank()) {
            throw new IllegalArgumentException(WorkflowErrorCode.FLOW_INST_CHANGE_URGENCY_ID_NULL.getMessage());
        }

        ProcessInstance instance = processInstanceRepository.findById(instId)
                .orElseThrow(() -> new WorkflowBusinessException(WorkflowErrorCode.FLOW_INST_NOT_EXIST.getMessage()));

        // 20261130-chenweihua：软删除只是「从用户可见范围移除 + 冻结」，
        // 不能把引擎实例物理删掉，否则管理员恢复后引擎里已无实例，流程永远无法继续办理。
        // 彻底删除才走 ProcessInstancePurgeService；这里只做引擎侧挂起，恢复时再激活。
        String procInstId = resolveProcInstId(instId);
        try {
            if (flowableEngineGateway.isInstanceRunningInEngine(procInstId)) {
                flowableEngineGateway.suspendProcessInstance(procInstId);
                log.info("软删除已冻结引擎实例: instId={}, procInstId={}", instId, procInstId);
            }
        } catch (Exception e) {
            // 业务删除标记是用户可见性的权威开关，引擎挂起失败只记录告警，不阻断隐藏
            log.warn("软删除时引擎挂起失败，业务删除标记照常提交: instId={}, procInstId={}, err={}",
                    instId, procInstId, e.getMessage());
        }

        try {
            instance.setDeleteStatus(1); // 1=已删除
            instance.setUpdateTime(LocalDateTime.now());
            processInstanceRepository.update(instance);
            log.info("删除流程实例成功（逻辑删除）: instId={}, deleteStatus=1", instId);
        } catch (Exception e) {
            log.error("标记逻辑删除失败: instId={}", instId, e);
            throw new WorkflowBusinessException(WorkflowErrorCode.FLOW_INST_DELETE_FAIL.getMessage());
        }
    }

    /**
     * 恢复流程实例
     * 
     * @param instId 流程实例ID
     * @param operatorId 操作人ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void restoreProcessInst(String instId, String operatorId) {
        log.info("恢复流程实例: instId={}, operatorId={}", instId, operatorId);

        if (instId == null || instId.isBlank()) {
            throw new IllegalArgumentException(WorkflowErrorCode.FLOW_INST_CHANGE_URGENCY_ID_NULL.getMessage());
        }

        ProcessInstance instance = processInstanceRepository.findById(instId)
                .orElseThrow(() -> new WorkflowBusinessException(WorkflowErrorCode.FLOW_INST_NOT_EXIST.getMessage() + "或未删除"));

        if (instance.getDeleteStatus() == null || !instance.getDeleteStatus().equals(1)) {
            throw new WorkflowBusinessException(WorkflowErrorCode.FLOW_INST_NOT_EXIST.getMessage() + "或未删除");
        }

        instance.setDeleteStatus(0); // 0=未删除
        instance.setUpdateTime(LocalDateTime.now());
        processInstanceRepository.update(instance);

        // 补正同源缺陷）：引擎激活同样只认 procInstId。
        // 原来这一层失败只 log.warn 继续 —— 而由于传错 ID，它<b>必然</b>失败，
        // 于是每次「恢复」都是：本地 deleteStatus 清零了、引擎里实例却仍是删除态，
        // 静默分裂且日志只有一行 warn。修正 ID 后失败才是真失败，此时保留 warn 降级语义不变。
        String procInstId = resolveProcInstId(instId);
        try {
            flowableEngineGateway.activateProcessInstance(procInstId);
            log.info("Flowable引擎激活成功: instId={}, procInstId={}", instId, procInstId);
        } catch (Exception e) {
            log.warn("Flowable引擎激活失败，本地恢复已完成: instId={}, procInstId={}, error={}",
                    instId, procInstId, e.getMessage());
        }

        log.info("恢复流程实例成功: instId={}, deleteStatus=0", instId);
    }

    /**
     * 停止流程实例
     * 
     * @param instId 流程实例ID
     * @param stepId 步骤ID
     * @param reason 终止原因
     * @param operatorId 操作人ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void stopProcessInst(String instId, String stepId, String reason, String operatorId) {
        log.info("停止流程: instId={}, stepId={}, reason={}, operatorId={}", instId, stepId, reason, operatorId);

        if (instId == null || instId.isBlank()) {
            throw new IllegalArgumentException(WorkflowErrorCode.FLOW_INST_CHANGE_URGENCY_ID_NULL.getMessage());
        }

        ProcessInstance instance = processInstanceRepository.findById(instId)
                .orElseThrow(() -> new WorkflowBusinessException(WorkflowErrorCode.FLOW_INST_NOT_EXIST.getMessage()));

        // 修复「终止」只改业务表、引擎从未真正停止的缺陷。
        // 原实现直接拿业务 instId 查引擎（引擎 ID_ ≠ instId，businessKey 才 = instId），
        // isInstanceRunningInEngine 恒为 false，引擎终止一次都没执行过。
        // 改为与 terminate 同一范式：stopInEngineIfRunning 内部经 resolveProcInstId
        // 折算真实引擎 ID，幂等终止；引擎终止失败即抛异常回滚，绝不提交业务状态。
        stopInEngineIfRunning(instId, (reason == null || reason.isBlank()) ? "流程终止" : reason);

        instance.setStatus(ProcessInstance.STATUS_TERMINATED); // 经枚举映射落库为 9=已终止
        instance.setEndTime(LocalDateTime.now());
        // 20261130-chenweihua：终止即终态，解除冻结标记，与 terminate 保持一致
        instance.setHoldUpStatus(0);
        instance.setUpdateTime(LocalDateTime.now());
        processInstanceRepository.update(instance);
        // status=9 已是终态，update 之后冻结运行时快照（与 terminate 同口径）
        processInstanceSnapshotService.persistEndSnapshot(instId);
        log.info("停止流程成功: instId={}, status={}", instId, ProcessInstance.STATUS_TERMINATED);
    }
}
