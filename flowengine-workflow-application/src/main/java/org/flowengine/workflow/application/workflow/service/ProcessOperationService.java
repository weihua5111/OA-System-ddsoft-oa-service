package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter;
import org.flowengine.workflow.application.workflow.dto.ProcessBackDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessCCDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessUrgeDTO;
import org.flowengine.workflow.application.workflow.vo.InstBackVO;
import org.flowengine.workflow.application.workflow.vo.InstCCVO;
import org.flowengine.workflow.application.workflow.vo.InstUrgeVO;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.model.instance.InstBack;
import org.flowengine.workflow.domain.model.instance.InstCc;
import org.flowengine.workflow.domain.model.instance.InstFavorite;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.model.instance.InstRelatedData;
import org.flowengine.workflow.domain.model.instance.InstTimingSubmit;
import org.flowengine.workflow.domain.model.instance.InstUrge;
import org.flowengine.workflow.domain.model.subscription.WfSubscribe;
import org.flowengine.workflow.domain.model.task.EngineTask;
import org.flowengine.workflow.domain.model.user.StepSignUser;
import org.flowengine.workflow.domain.repository.InstBackRepository;
import org.flowengine.workflow.domain.repository.InstCcRepository;
import org.flowengine.workflow.domain.repository.InstFavoriteRepository;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.InstRelatedDataRepository;
import org.flowengine.workflow.domain.repository.InstTimingSubmitRepository;
import org.flowengine.workflow.domain.repository.InstUrgeRepository;
import org.flowengine.workflow.domain.repository.StepSignUserRepository;
import org.flowengine.workflow.domain.repository.WfSubscribeRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
// AD-002 第十三批未收口项（口径与端口不等价，逐条说明见字段处注释）：
// - instBackMapper / instCCMapper：出参直接进 WorkflowPOConverter 的 PO 重载，
//   该转换器是本波红线文件（不得新增 FromDomain 重载），改端口即等于改出参结构；
// - stepSignUserMapper：仅 insert 保留，端口 StepSignUserRepository#insert 会经
//   convertToPO 触发 StepSignUserPO#setStepSignUserId 的 UUID 兜底，
//   与现网「不调 setter → 该列不进 INSERT」的落库列集不等价；
// - opinionMapper：意见写入敏感区，按红线原样保留。
import org.flowengine.workflow.infrastructure.workflow.mapper.InstBackMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstCCMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.OpinionMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepSignUserMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstCCPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepSignUserPO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 流程实例操作服务 - 退回/催办/抄送
 */
@Service
@RequiredArgsConstructor
public class ProcessOperationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ProcessOperationService.class);

    private final InstBackRepository instBackRepository;
    private final InstBackMapper instBackMapper;
    private final InstUrgeRepository instUrgeRepository;
    private final InstCcRepository instCcRepository;
    private final InstCCMapper instCCMapper;
    private final FlowableEngineGateway flowableEngineGateway;
    // 办理人归属校验 + 登录态解析
    private final TaskSupportService taskSupportService;
    private final InstInfoRepository instInfoRepository;
    private final StepSignUserRepository stepSignUserRepository;
    private final StepSignUserMapper stepSignUserMapper;
    private final InstFavoriteRepository instFavoriteRepository;
    private final WfSubscribeRepository wfSubscribeRepository;
    private final InstRelatedDataRepository instRelatedDataRepository;
    private final InstTimingSubmitRepository instTimingSubmitRepository;
    // 红线保留：意见写入（评分）直连 OpinionMapper，列集与写入语义不在本波收口范围
    private final OpinionMapper opinionMapper;

    /**
     * 退回流程
     * 对应 flowsvc 的 jumpPrevStep 功能
     */
    @Transactional(rollbackFor = Exception.class)
    public void backProcess(ProcessBackDTO dto) {
        log.info("退回流程: instId={}, fromStep={}, toStep={}, toUserId={}",
                dto.getInstId(), dto.getFromStepId(), dto.getToStepId(), dto.getToUserId());

        // 1. 获取当前流程实例
        InstInfo instInfo = instInfoRepository.findByInstId(dto.getInstId()).orElse(null);
        if (instInfo == null) {
            throw new WorkflowBusinessException("流程实例不存在");
        }

        // 2. 获取当前任务
        String currentTaskId = instInfo.getTaskid();
        if (currentTaskId == null || currentTaskId.isEmpty()) {
            throw new WorkflowBusinessException("当前没有进行中的任务");
        }

        // 退回前校验当前登录人是否为当前任务办理人，防越权退回他人流程
        String operatorId = taskSupportService.resolveLoginUserId();
        if (operatorId == null || operatorId.isBlank()) {
            throw new WorkflowBusinessException("无法识别当前操作人，禁止退回");
        }
        EngineTask currentTask = flowableEngineGateway.findTaskById(currentTaskId);
        if (currentTask == null) {
            throw new WorkflowBusinessException("任务不存在或已完成: " + currentTaskId);
        }
        if (!taskSupportService.isAuthorizedTaskHandler(currentTaskId, operatorId, currentTask.assignee())) {
            log.warn("[backProcess] 越权退回拦截: operator={}, taskId={}, assignee={}",
                    operatorId, currentTaskId, currentTask.assignee());
            throw new WorkflowBusinessException("无权退回：当前用户不是该任务办理人");
        }

        // 3. 记录退回前的状态
        String fromStepId = dto.getFromStepId();
        if (fromStepId == null) {
            fromStepId = instInfo.getStepid();
        }

        // 4. 执行Flowable驳回
        try {
            // 注意：实参顺序沿用迁移前写法（toStepId 落在引擎签名的 reason 形参位），不得顺手修正
            flowableEngineGateway.rejectTask(currentTaskId, dto.getToStepId(),
                    "流程退回: " + (dto.getOpinion() != null ? dto.getOpinion() : ""));
        } catch (Exception e) {
            log.error("Flowable驳回失败: {}", e.getMessage());
            // 驳回失败，继续记录退回信息
        }

        // 5. 保存退回记录（ R2-045：fromUserId 取登录态，不采信 DTO）
        InstBack back = new InstBack();
        back.setInstId(dto.getInstId());
        back.setFromStepId(fromStepId);
        back.setFromUserId(operatorId);
        back.setToStepId(dto.getToStepId());
        back.setToUserId(dto.getToUserId());
        back.setBackTime(LocalDateTime.now());
        back.setOpinion(dto.getOpinion());
        instBackRepository.insert(back);

        // 6. 更新实例状态为退回中
        instInfoRepository.updateStatus(dto.getInstId(), 5); // 5: 退回中

        // 7. 如果有目标办理人，添加到会签用户
        if (dto.getToUserId() != null && !dto.getToUserId().isEmpty()) {
            // 红线/未收口：端口 insert 会经 convertToPO 触发 step_sign_user_id 的 UUID 兜底，
            // 与本处「不调该 setter → 列不进 INSERT」的现网列集不等价，保留 Mapper 直连。
            StepSignUserPO signUser = new StepSignUserPO();
            signUser.setStepid(dto.getToStepId());
            signUser.setInstid(dto.getInstId());
            signUser.setUserId(dto.getToUserId());
            signUser.setUserType(1); // 主办理人
            signUser.setDealStatus(0); // 未处理
            signUser.setCreateTime(LocalDateTime.now());
            stepSignUserMapper.insert(signUser);
        }

        log.info("流程退回成功: instId={}, fromStep={}, toStep={}",
                dto.getInstId(), fromStepId, dto.getToStepId());
    }

    /**
     * 退回流程到上一个节点（简化版）
     */
    @Transactional(rollbackFor = Exception.class)
    public void backToPreviousStep(String taskId, String opinion, String userId) {
        log.info("退回到上一步: taskId={}, opinion={}, userId={}", taskId, opinion, userId);

        // 1. 获取当前任务
        StepSignUser task = stepSignUserRepository.findByTaskId(taskId);
        if (task == null) {
            throw new WorkflowBusinessException("任务不存在: " + taskId);
        }

        // 2. 执行驳回到上一步
        flowableEngineGateway.rejectToPreviousStep(taskId, opinion);

        // 3. 获取可驳回的步骤
        List<Map<String, Object>> rejectableSteps = flowableEngineGateway.getRejectableSteps(taskId);
        if (!rejectableSteps.isEmpty()) {
            Map<String, Object> previousStep = rejectableSteps.get(0);
            String toStepId = (String) previousStep.get("stepId");
            String toUserId = (String) previousStep.get("assignee");

            // 4. 保存退回记录
            ProcessBackDTO dto = new ProcessBackDTO();
            dto.setInstId(task.getInstid());
            dto.setFromStepId(task.getStepid());
            dto.setFromUserId(userId);
            dto.setToStepId(toStepId);
            dto.setToUserId(toUserId);
            dto.setOpinion(opinion);

            InstBack back = new InstBack();
            back.setInstId(dto.getInstId());
            back.setFromStepId(dto.getFromStepId());
            back.setFromUserId(dto.getFromUserId());
            back.setToStepId(dto.getToStepId());
            back.setToUserId(dto.getToUserId());
            back.setBackTime(LocalDateTime.now());
            back.setOpinion(opinion);
            instBackRepository.insert(back);

            // 5. 更新实例状态
            instInfoRepository.updateStatus(dto.getInstId(), 5);
        }

        log.info("退回到上一步成功: taskId={}", taskId);
    }

    /**
     * 获取退回记录
     */
    public List<InstBackVO> getBackHistory(String instId) {
        // 未收口：WorkflowPOConverter#toInstBackVOList 只吃 InstBackPO，本波禁改该转换器，
        // 端口出参 InstBack 无对应 FromDomain 重载，改接会丢/变 VO 字段口径。
        return WorkflowPOConverter.INSTANCE.toInstBackVOList(instBackMapper.selectByInstId(instId));
    }

    /**
     * 催办流程
     */
    @Transactional(rollbackFor = Exception.class)
    public void urgeProcess(ProcessUrgeDTO dto) {
        // 催办发起人取登录态，不采信 DTO 的 fromUserId
        String operatorId = taskSupportService.resolveLoginUserId();
        log.info("催办流程: instId={}, fromUser={}, toUser={}",
                dto.getInstId(), operatorId, dto.getToUserId());

        InstUrge urge = new InstUrge();
        urge.setInstId(dto.getInstId());
        urge.setStepId(dto.getStepId());
        urge.setFromUserId(operatorId);
        urge.setToUserId(dto.getToUserId());
        urge.setTaskId(dto.getTaskId());
        urge.setUrgeTime(LocalDateTime.now());
        instUrgeRepository.insert(urge);

        log.info("流程催办成功");
    }

    /**
     * 获取催办记录
     */
    public List<InstUrgeVO> getUrgeHistory(String instId) {
        return WorkflowPOConverter.INSTANCE.toInstUrgeVOListFromDomain(instUrgeRepository.findByInstId(instId));
    }

    public List<InstUrgeVO> getMyUrge(String userId) {
        return WorkflowPOConverter.INSTANCE.toInstUrgeVOListFromDomain(instUrgeRepository.findByUserId(userId));
    }

    /**
     * 抄送流程
     */
    @Transactional(rollbackFor = Exception.class)
    public void ccProcess(ProcessCCDTO dto) {
        log.info("抄送流程: instId={}, toUsers={}", dto.getInstId(), dto.getToUserIds());

        if (dto.getToUserIds() == null || dto.getToUserIds().isEmpty()) {
            return;
        }

        // 原为 for 循环内逐条 insert，抄送 N 人 = N 次数据库往返
        //          （规范 §4.3「批量写用 batch 接口，禁止逐条提交」）。
        //          改为收集后一次 MyBatis-Plus insert(Collection) 批量提交。
        //          注意 LocalDateTime.now() 保留在 map 内部，与原实现一致（每条各自取时间）。
        // 抄送发起人取登录态，不采信 DTO 的 fromUserId
        String operatorId = taskSupportService.resolveLoginUserId();
        List<InstCc> ccList = dto.getToUserIds().stream()
                .map(toUserId -> {
                    InstCc cc = new InstCc();
                    cc.setInstId(dto.getInstId());
                    cc.setStepId(dto.getStepId());
                    cc.setTaskId(dto.getTaskId());
                    cc.setCcFormUserId(operatorId);
                    cc.setCcToUserId(toUserId);
                    cc.setCcTime(LocalDateTime.now());
                    cc.setReadStatus(0);
                    return cc;
                })
                .collect(Collectors.toList());
        instCcRepository.insertBatch(ccList);

        log.info("流程抄送成功");
    }

    /**
     * 获取我的抄送
     */
    public List<InstCCVO> getMyCC(String userId) {
        // 未收口：WorkflowPOConverter#toInstCCVOList 只吃 InstCCPO（红线文件，禁改），
        // InstCc 端口出参无 FromDomain 重载；selectUnreadByUserId 同因保留，见 getUnreadCC。
        return WorkflowPOConverter.INSTANCE.toInstCCVOList(instCCMapper.selectByUserId(userId));
    }

    public List<InstCCVO> getUnreadCC(String userId) {
        return WorkflowPOConverter.INSTANCE.toInstCCVOList(instCCMapper.selectUnreadByUserId(userId));
    }

    /**
     * 标记抄送已读
     */
    @Transactional(rollbackFor = Exception.class)
    public void markCCAsRead(Long ccId) {
        instCcRepository.markAsReadByCcId(ccId);
    }

    /**
     * 获取抄送记录
     */
    public List<InstCCVO> getCCHistory(String instId) {
        return WorkflowPOConverter.INSTANCE.toInstCCVOList(instCCMapper.selectByInstId(instId));
    }

    // ==================== 流程概况与步骤处理信息 ====================

    /**
     * 获取流程实例概况
     */
    public Map<String, Object> getProcessInstProfile(String processInstId) {
        InstInfo instInfo = instInfoRepository.findByInstId(processInstId).orElse(null);
        if (instInfo == null) {
            // 对齐强约束：实例不存在必须抛业务异常，禁止返回带 error 字段的“成功响应”造成假可用。
            throw new WorkflowBusinessException("流程实例不存在: " + processInstId);
        }
        Map<String, Object> profile = new HashMap<>();
        profile.put("instId", instInfo.getInstId());
        profile.put("procId", instInfo.getProcId());
        // InstInfoPO 的三个兼容 getter 在领域模型上不存在，按各自实现逐字内联：
        // getProcName() = name != null ? name : processName；getStepName() = currentStepName；getTitle() = name
        profile.put("procName", instInfo.getName() != null ? instInfo.getName() : instInfo.getProcessName());
        profile.put("stepId", instInfo.getStepid());
        profile.put("stepName", instInfo.getCurrentStepName());
        profile.put("status", instInfo.getStatus());
        profile.put("starter", instInfo.getStarter());
        profile.put("startTime", instInfo.getCreateTime());
        profile.put("businessKey", instInfo.getBusinessKey());
        profile.put("title", instInfo.getName());
        return profile;
    }

    /**
     * 获取步骤处理信息
     */
    public Map<String, Object> getInstStepDealInfo(String processInstId) {
        List<StepSignUser> signs = stepSignUserRepository.listByInstId(processInstId);
        Map<String, Object> result = new HashMap<>();
        List<Map<String, Object>> stepInfoList = new ArrayList<>();
        for (StepSignUser sign : signs) {
            Map<String, Object> stepInfo = new HashMap<>();
            stepInfo.put("stepId", sign.getStepid());
            stepInfo.put("stepName", sign.getTaskId());
            stepInfo.put("userId", sign.getUserId());
            stepInfo.put("dealStatus", sign.getDealStatus());
            stepInfo.put("dealTime", sign.getDealTime());
            // StepSignUserPO#getOpinion 是恒 null 的兼容 getter，领域模型未带入，键与 null 值一并保留
            stepInfo.put("opinion", null);
            stepInfoList.add(stepInfo);
        }
        result.put("steps", stepInfoList);
        result.put("totalCount", stepInfoList.size());
        return result;
    }

    /**
     * 获取步骤处理结果
     */
    public Map<String, Object> getInstStepDealResult(String processInstId) {
        List<StepSignUser> signs = stepSignUserRepository.listByInstId(processInstId);
        Map<String, Object> result = new HashMap<>();
        List<Map<String, Object>> results = new ArrayList<>();
        for (StepSignUser sign : signs) {
            if (sign.getDealStatus() != null && sign.getDealStatus() > 0) {
                Map<String, Object> r = new HashMap<>();
                r.put("stepId", sign.getStepid());
                r.put("stepName", sign.getTaskId());
                r.put("userId", sign.getUserId());
                // 同为 PO 的恒 null 兼容 getter，键与 null 值保留
                r.put("dealResult", null);
                r.put("dealTime", sign.getDealTime());
                results.add(r);
            }
        }
        result.put("results", results);
        result.put("totalCount", results.size());
        return result;
    }

    // ==================== 收藏/订阅/联动 ====================

    /**
     * 收藏流程
     */
    @Transactional(rollbackFor = Exception.class)
    public void favoriteProcess(String processInstId, String userId) {
        log.info("收藏流程: instId={}, userId={}", processInstId, userId);
        if (processInstId == null || processInstId.isBlank()) {
            throw new WorkflowBusinessException("流程实例ID不能为空");
        }
        if (userId == null || userId.isBlank()) {
            throw new WorkflowBusinessException("用户ID不能为空");
        }
        InstInfo inst = instInfoRepository.findByInstId(processInstId).orElse(null);
        if (inst == null || (inst.getDeleteStatus() != null && inst.getDeleteStatus() > 0)) {
            throw new WorkflowBusinessException("流程实例不存在");
        }

        // 迁移兼容：同一用户对同一实例的收藏保持幂等，避免重复点击导致重复记录。
        if (instFavoriteRepository.existsByUserAndInst(userId, processInstId)) {
            return;
        }

        // 领域模型只有 @Builder 全参构造，按 builder 逐字段等价替换原「new + 三个 setter」写法，
        // 未赋值的 id 保持 null，落库列集与迁移前一致。
        InstFavorite favorite = InstFavorite.builder()
                .userId(userId)
                .instId(processInstId)
                .createTime(LocalDateTime.now())
                .build();
        instFavoriteRepository.save(favorite);
    }

    /**
     * 取消收藏
     */
    @Transactional(rollbackFor = Exception.class)
    public void cancelFavoriteProcess(String processInstId, String userId) {
        log.info("取消收藏: instId={}, userId={}", processInstId, userId);
        if (processInstId == null || processInstId.isBlank()) {
            throw new WorkflowBusinessException("流程实例ID不能为空");
        }
        if (userId == null || userId.isBlank()) {
            throw new WorkflowBusinessException("用户ID不能为空");
        }

        // 迁移兼容：取消收藏保持幂等，即使目标不存在也不报错，避免旧端重复点击失败。
        instFavoriteRepository.deleteByUserAndInst(userId, processInstId);
    }

    /**
     * 订阅动态
     */
    public Map<String, Object> flowSubscribe(String processInstId, String userId) {
        log.info("订阅动态: instId={}, userId={}", processInstId, userId);
        if (processInstId == null || processInstId.isBlank()) {
            throw new WorkflowBusinessException("流程实例ID不能为空");
        }
        if (userId == null || userId.isBlank()) {
            throw new WorkflowBusinessException("用户ID不能为空");
        }

        InstInfo inst = instInfoRepository.findByInstId(processInstId).orElse(null);
        if (inst == null || (inst.getDeleteStatus() != null && inst.getDeleteStatus() > 0)) {
            throw new WorkflowBusinessException("流程实例不存在");
        }

        WfSubscribe exists = wfSubscribeRepository.findByUserAndTarget(
                userId,
                "PROCESS_INST",
                null,
                processInstId,
                "ACTIVE"
        );

        // 迁移兼容：重复订阅不重复写库，保持幂等并返回已订阅状态。
        if (exists == null) {
            WfSubscribe subscribe = new WfSubscribe();
            subscribe.setSubscribeId(java.util.UUID.randomUUID().toString().replace("-", ""));
            subscribe.setSubscribeType("PROCESS_INST");
            subscribe.setInstId(processInstId);
            subscribe.setProcId(inst.getProcId());
            // InstInfoPO#getProcName 兼容口径（name 优先，回落 process_name）逐字内联
            subscribe.setProcName(inst.getName() != null ? inst.getName() : inst.getProcessName());
            subscribe.setUserId(userId);
            subscribe.setUserName(userId);
            subscribe.setStatus("ACTIVE");
            subscribe.setNotifyTypes("IN_APP");
            subscribe.setSubscribeTime(LocalDateTime.now());
            subscribe.setCreateTime(LocalDateTime.now());
            subscribe.setUpdateTime(LocalDateTime.now());
            subscribe.setDelFlag(0);
            wfSubscribeRepository.insert(subscribe);
            exists = subscribe;
        }

        Map<String, Object> result = new HashMap<>();
        result.put("subscribed", true);
        result.put("userId", userId);
        result.put("instId", processInstId);
        result.put("subscribeId", exists.getSubscribeId());
        return result;
    }

    /**
     * 联动操作
     */
    public Map<String, Object> linkButton(String processInstId, String stepId, String buttonKey, String userId) {
        log.info("联动操作: instId={}, stepId={}, buttonKey={}, userId={}", processInstId, stepId, buttonKey, userId);
        if (processInstId == null || processInstId.isBlank()) {
            throw new WorkflowBusinessException("流程实例ID不能为空");
        }
        if (buttonKey == null || buttonKey.isBlank()) {
            throw new WorkflowBusinessException("按钮标识不能为空");
        }

        InstInfo inst = instInfoRepository.findByInstId(processInstId).orElse(null);
        if (inst == null || (inst.getDeleteStatus() != null && inst.getDeleteStatus() > 0)) {
            throw new WorkflowBusinessException("流程实例不存在");
        }

        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("buttonKey", buttonKey);
        result.put("stepId", stepId);
        result.put("instId", processInstId);
        result.put("status", inst.getStatus());
        // 兼容旧端联动脚本：返回 canOperate/canClick，避免只给 success=true 造成“假可用”判断。
        boolean canOperate = inst.getStatus() != null && inst.getStatus() == 1;
        result.put("canOperate", canOperate);
        result.put("canClick", canOperate);
        return result;
    }

    // ==================== 意见评分 ====================

    /**
     * 添加意见评分
     */
    @Transactional(rollbackFor = Exception.class)
    public void addOpinionScore(Map<String, Object> scoreData) {
        log.info("添加意见评分: data={}", scoreData);
        if (scoreData == null || scoreData.isEmpty()) {
            throw new WorkflowBusinessException("评分参数不能为空");
        }

        String opinionId = asString(scoreData.get("opinionId"));
        if (opinionId == null || opinionId.isBlank()) {
            opinionId = asString(scoreData.get("id"));
        }
        Integer score = asInteger(scoreData.get("score"));
        String scoreUserId = asString(scoreData.get("scoreUserId"));
        if (scoreUserId == null || scoreUserId.isBlank()) {
            scoreUserId = asString(scoreData.get("userId"));
        }

        if (opinionId == null || opinionId.isBlank()) {
            throw new WorkflowBusinessException("意见ID不能为空");
        }
        if (score == null || score < 0 || score > 5) {
            throw new WorkflowBusinessException("评分范围必须在0-5之间");
        }

        // 红线保留：意见评分写入直连 OpinionMapper#updateScore（意见写入敏感区，
        // 列集与更新语义不在本波收口范围），不改端口、不改参数顺序。
        int updated = opinionMapper.updateScore(opinionId, score, scoreUserId);
        if (updated <= 0) {
            throw new WorkflowBusinessException("意见不存在或评分更新失败");
        }
    }

    // ==================== 相关数据 ====================

    /**
     * 保存相关数据
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveInstRelatedData(String processInstId, Map<String, Object> relatedData) {
        log.info("保存相关数据: instId={}", processInstId);
        if (processInstId == null || processInstId.isBlank()) {
            throw new WorkflowBusinessException("instId不能为空");
        }
        if (relatedData == null || relatedData.isEmpty()) {
            throw new WorkflowBusinessException("relatedData不能为空");
        }

        String stepId = asString(relatedData.get("stepId"));
        if (stepId == null || stepId.isBlank()) {
            stepId = "default";
        }

        String loginName = asString(relatedData.get("loginName"));
        if (loginName == null || loginName.isBlank()) {
            loginName = asString(relatedData.get("userId"));
        }

        InstRelatedData dataPO = InstRelatedData.builder()
                .id(java.util.UUID.randomUUID().toString().replace("-", ""))
                .instId(processInstId)
                .stepId(stepId)
                .loginName(loginName)
                .userName(asString(relatedData.get("userName")))
                .moduleName(asString(relatedData.get("moduleName")))
                .dateId(asString(relatedData.get("dateId")))
                // 迁移兼容：保存原始业务载荷，保证旧端相关数据弹窗可回放。
                .dataContent(com.alibaba.fastjson2.JSON.toJSONString(relatedData))
                .createTime(LocalDateTime.now())
                .sortNo(asInteger(relatedData.get("sortNo")) == null ? 0 : asInteger(relatedData.get("sortNo")))
                .build();

        int inserted = instRelatedDataRepository.save(dataPO);
        if (inserted <= 0) {
            throw new WorkflowBusinessException("保存相关数据失败");
        }
    }

    /**
     * 获取相关数据
     */
    public Map<String, Object> getInstRelatedData(String processInstId) {
        List<Map<String, Object>> list = getInstRelatedDataList(processInstId);
        Map<String, Object> result = new HashMap<>();
        result.put("instId", processInstId);
        // 兼容旧端：保留 list 与 latest 双字段，避免前端读取单条/列表时字段断点。
        result.put("list", list);
        result.put("latest", list.isEmpty() ? null : list.get(0));
        return result;
    }

    /**
     * 获取相关数据列表
     */
    public List<Map<String, Object>> getInstRelatedDataList(String processInstId) {
        if (processInstId == null || processInstId.isBlank()) {
            return new ArrayList<>();
        }
        List<InstRelatedData> rows = instRelatedDataRepository.findByInstIdAndStepId(processInstId, "default");
        List<Map<String, Object>> result = new ArrayList<>();
        for (InstRelatedData row : rows) {
            Map<String, Object> item = new HashMap<>();
            item.put("id", row.getId());
            item.put("instId", row.getInstId());
            item.put("stepId", row.getStepId());
            item.put("dateId", row.getDateId());
            item.put("loginName", row.getLoginName());
            item.put("userName", row.getUserName());
            item.put("moduleName", row.getModuleName());
            item.put("createTime", row.getCreateTime());
            item.put("sortNo", row.getSortNo());
            item.put("dataContent", row.getDataContent());
            result.add(item);
        }
        return result;
    }

    /**
     * 删除相关数据
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteInstRelatedDataById(String id) {
        log.info("删除相关数据: id={}", id);
        if (id == null || id.isBlank()) {
            throw new WorkflowBusinessException("id不能为空");
        }
        int deleted = instRelatedDataRepository.deleteById(id);
        if (deleted <= 0) {
            throw new WorkflowBusinessException("相关数据不存在或已删除");
        }
    }

    // ==================== 日志 ====================

    /**
     * 获取流程监控日志
     */
    public List<Map<String, Object>> getFlowLogList(String processInstId) {
        List<StepSignUser> signs = stepSignUserRepository.listByInstId(processInstId);
        List<Map<String, Object>> logs = new ArrayList<>();
        for (StepSignUser sign : signs) {
            Map<String, Object> logEntry = new HashMap<>();
            logEntry.put("stepId", sign.getStepid());
            logEntry.put("stepName", sign.getTaskId());
            logEntry.put("userId", sign.getUserId());
            // PO 的恒 null 兼容 getter（getDealResult/getOpinion），键与 null 值一并保留
            logEntry.put("action", null);
            logEntry.put("time", sign.getDealTime());
            logEntry.put("opinion", null);
            logs.add(logEntry);
        }
        return logs;
    }

    // ==================== 催办 ====================

    /**
     * 单用户催办
     */
    @Transactional(rollbackFor = Exception.class)
    public void urgeSingleUser(String processInstId, String targetUserId, String operatorUserId) {
        log.info("单用户催办: instId={}, targetUserId={}, operator={}", processInstId, targetUserId, operatorUserId);
        InstUrge urge = new InstUrge();
        urge.setInstId(processInstId);
        urge.setToUserId(targetUserId);
        urge.setFromUserId(operatorUserId);
        urge.setUrgeTime(LocalDateTime.now());
        instUrgeRepository.insert(urge);
    }

    /**
     * 删除定时提交（兼容旧端 /process/deleteInstTimingSubmit）。
     *
     * 迁移兼容：按 taskId 定位 fe_wf_timing_submit 记录并执行逻辑删除/取消，
     * 若未找到记录则明确返回失败，避免“success=true 但无真实动作”的伪实现。
     */
    public boolean deleteInstTimingSubmit(String taskId) {
        if (taskId == null || taskId.isBlank()) {
            throw new WorkflowBusinessException("taskId不能为空");
        }
        log.info("删除定时提交(兼容): taskId={}", taskId);

        InstTimingSubmit timing = instTimingSubmitRepository.findByTaskId(taskId);
        if (timing == null) {
            throw new WorkflowBusinessException("定时提交记录不存在");
        }

        int deleted = instTimingSubmitRepository.deleteByInstId(timing.getInstId());
        int cancelled = instTimingSubmitRepository.cancelByInstId(timing.getInstId());
        return deleted > 0 || cancelled > 0;
    }

    /**
     * 安全读取字符串参数，兼容Map入参中的多类型值。
     */
    private String asString(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    /**
     * 安全读取整型参数，避免评分等数值字段因类型差异导致ClassCast异常。
     */
    private Integer asInteger(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Integer i) {
            return i;
        }
        if (value instanceof Number n) {
            return n.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(value));
        } catch (NumberFormatException ex) {
            throw new WorkflowBusinessException("数值参数格式错误");
        }
    }
}
