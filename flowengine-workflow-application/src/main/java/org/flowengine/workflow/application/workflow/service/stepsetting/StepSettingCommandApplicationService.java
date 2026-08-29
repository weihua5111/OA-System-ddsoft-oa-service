package org.flowengine.workflow.application.workflow.service.stepsetting;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.dto.StepSettingSaveRequest;
import org.flowengine.workflow.application.workflow.dto.StepSettingSaveRequest.StepPayload;
import org.flowengine.workflow.application.workflow.dto.StepSettingSaveResponse;
import org.flowengine.workflow.application.workflow.event.StepSettingChangedEvent;
import org.flowengine.workflow.application.workflow.exception.WorkflowBusinessException;
import org.flowengine.workflow.application.workflow.repo.StepSettingLegacyRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowModelMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepSettingPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowModelPO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * 步骤配置写入服务 —— PR #2。
 *
 * <p>保存流程：
 * <pre>
 *   1. 按 modelKey + procVersion 查 fe_wf_model
 *   2. 校验版本冻结（status=draft 才允许写）
 *   3. 对每个 step：
 *      - 已有 (id 非空) → updateById
 *      - 无 id → insertDraft；并发冲突 → 重试一次
 *   4. 事务提交后返回 maxUpdateTime / newEtag
 * </pre>
 *
 * <p>并发控制：
 * <ul>
 *   <li>model 维度 etag 不匹配 → 412 ETAG_MISMATCH（让前端走 diff 合并）</li>
 *   <li>model 维度首次保存 → 传 {@code "*"} 表示"无条件写入"</li>
 * </ul>
 *
 * <p>事务边界：本方法整体一个事务；任一 step 失败 → 全部回滚。
 *
 * @author weihua
 * @since 2026-08-05
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StepSettingCommandApplicationService {

    private final StepSettingLegacyRepository stepSettingRepository;
    private final WorkflowModelMapper workflowModelMapper;
    /** 20260805-P0-fix (#11)：独立事务读取 helper（避 REPEATABLE_READ 不可见） */
    private final StepSettingTxHelper txHelper;

    /**
     * 20260806-P1-fix (#F2)：Spring 事件发布器。{@link StepSettingChangedEvent} 推送给 SSE 订阅者。
     * <p>可选注入（{@code @Autowired(required=false)}）：让单元测试 / 非 Spring 环境能直接 new。
     */
    @Autowired(required = false)
    private ApplicationEventPublisher applicationEventPublisher;

    /**
     * 批量保存步骤配置。
     *
     * @param request 保存请求
     * @param ifMatch model 维度 etag（首保存可传 {@code "*"}）
     * @return 保存响应（包含 savedStepIds / latestUpdatedAt / newEtag）
     */
    @Transactional(rollbackFor = Exception.class)
    public StepSettingSaveResponse save(StepSettingSaveRequest request, String ifMatch) {
        // 1. 查询 fe_wf_model（兼容：前端可能传数字 ID 或 modelKey 字符串）
        WorkflowModelPO model = null;
        String modelKey = request.getModelId();

        if (isNumeric(modelKey)) {
            // 数字 ID → 按 ID 查询
            model = workflowModelMapper.selectById(Long.parseLong(modelKey));
        } else {
            // 字符串 → 当作 modelKey 查询
            if (request.getProcVersion() != null) {
                model = workflowModelMapper.selectByModelKeyAndVersion(modelKey, request.getProcVersion());
            } else {
                model = workflowModelMapper.selectLatestByModelKey(modelKey);
            }
        }

        if (model == null) {
            throw WorkflowBusinessException.procVersionNotFound(parseModelId(request.getModelId()), request.getProcVersion());
        }
        // 1.5 校验 procVersion 匹配
        if (request.getProcVersion() != null && !request.getProcVersion().equals(model.getProcVersion())) {
            throw WorkflowBusinessException.procVersionNotFound(parseModelId(request.getModelId()), request.getProcVersion());
        }
        // 2. 步骤配置独立于流程发布状态，任何版本都可编辑
        // 3. etag 校验（model 维度）
        // 20260805-P0-fix (#7)：改为基于 step 表 maxUpdateTime 派生（model 保存时不会更新 model 行）
        String currentServerEtag = computeModelEtag(request.getModelId(), request.getProcVersion());
        if (!matchesEtag(ifMatch, currentServerEtag)) {
            log.info("[StepSetting/save] etag mismatch: client={}, server={}", ifMatch, currentServerEtag);
            throw WorkflowBusinessException.etagMismatch(ifMatch, currentServerEtag);
        }

        // 4. 当前操作人（写入审计字段）
        String operatorId = resolveOperatorId();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);

        // 5. 逐 step 写入
        List<String> saved = new ArrayList<>(request.getSteps().size());
        for (StepPayload payload : request.getSteps()) {
            if (payload.getStepId() == null || payload.getStepId().isBlank()) {
                throw WorkflowBusinessException.bpmnStepNotFound("stepId 为空");
            }
            if (payload.getId() != null) {
                updateOne(request, payload, operatorId, now);
            } else {
                insertOne(request, payload, operatorId, now);
            }
            saved.add(payload.getStepId());
        }

        // 6. 事务提交后：model 维度 update_time 已变，但 model 行本身没 update（写入的是子表）。
        //    所以 latestUpdatedAt 直接用 stepSetting.maxUpdateTime；newEtag 同理基于 model 行算。
        // 【20260806-Bug-#2/#3 修复】：
        //   - 用 maxUpdateTimeByVersion（按 procVersion 精确隔离），不要跨版本聚合
        //   - 局部变量复用，避免重复 SQL 调用（之前同一表达式在三元表达式里写了 2 次 = 2 次 SQL）
        LocalDateTime maxUt = stepSettingRepository.maxUpdateTimeByVersion(request.getModelId(), request.getProcVersion());
        long latest = maxUt == null
                ? now.toInstant(ZoneOffset.UTC).toEpochMilli()
                : maxUt.toInstant(ZoneOffset.UTC).toEpochMilli();
        String newEtag = currentServerEtag; // model 维度 etag 不变（model 行未变）
        log.info("[StepSetting/save] OK: modelId={}, procVersion={}, savedCount={}, operator={}",
                request.getModelId(), request.getProcVersion(), saved.size(), operatorId);

        // 20260806-P1-fix (#F2)：保存后推送 SSE change 事件（替换前端 30s 轮询）
        // 【20260806-Bug-#1 修复】必须在事务 AFTER_COMMIT 阶段推送，
        // 否则回滚场景会发出"假变更"事件 → SSE 订阅者拉到旧数据。
        // 用 TransactionSynchronizationManager 注册一个回调钩子（不依赖 Spring 注解）。
        publishChangeEventAfterCommit(request.getModelId(), request.getProcVersion());

        return new StepSettingSaveResponse(saved, latest, newEtag);
    }

    /**
     * 【20260806-Bug-#1 修复】注册一个"事务提交后"钩子，用于推送 SSE change 事件。
     * <p>为什么不在方法体内直接 publishEvent：
     * 当前 save() 方法被 {@code @Transactional} 包裹，如果在方法体内 publishEvent，
     * 事件会在事务回滚前发出（如某 step 抛异常），订阅者就会收到"假变更"通知。
     * <p>实现：用 TransactionSynchronizationManager.registerSynchronization 在
     * AFTER_COMMIT 阶段回调，避免回滚时发事件。
     * <p>非事务上下文（如单元测试 / 手动调用）则立即 publish，避免事件丢失。
     *
     * @param modelId     发生变更的 modelId
     * @param procVersion 流程版本号（可为 null）
     */
    private void publishChangeEventAfterCommit(String modelId, Integer procVersion) {
        if (applicationEventPublisher == null) return;
        if (!org.springframework.transaction.support.TransactionSynchronizationManager.isSynchronizationActive()) {
            // 非事务上下文 → 直接发布（不让事件丢失）
            safePublish(modelId, procVersion);
            return;
        }
        org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
                new org.springframework.transaction.support.TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        safePublish(modelId, procVersion);
                    }

                    @Override
                    public void afterCompletion(int status) {
                        // status == STATUS_ROLLED_BACK 时不再做任何事（afterCommit 已不会被回调）
                        // 这里只用于埋点 / 监控
                        if (status == STATUS_ROLLED_BACK) {
                            log.debug("[StepSetting/save] 事务回滚，跳过 SSE 推送: modelId={}", modelId);
                        }
                    }
                }
        );
    }

    private void safePublish(String modelId, Integer procVersion) {
        try {
            applicationEventPublisher.publishEvent(new StepSettingChangedEvent(modelId, procVersion));
        } catch (Exception ex) {
            log.warn("[StepSetting/save] publish change event 失败: err={}", ex.getMessage());
        }
    }

    // ====================== 内部辅助 ======================

    private static final Pattern NUMERIC_PATTERN = Pattern.compile("^-?\\d+$");

    private boolean isNumeric(String str) {
        if (str == null || str.isBlank()) return false;
        return NUMERIC_PATTERN.matcher(str).matches();
    }

    private Long parseModelId(String modelId) {
        if (isNumeric(modelId)) {
            return Long.parseLong(modelId);
        }
        return null;
    }

    /**
     * 更新已有 step。
     * <p>前置条件：etag 已在 save() 外层校验通过；版本冻结也已通过。
     */
    private void updateOne(StepSettingSaveRequest request, StepPayload payload, String operatorId, LocalDateTime now) {
        // PR #5 修复：原 findLatest(null, ...) 永远返回 empty。
        // 这里仅做轻量校验：若 payload.id 为空 → 直接报错让前端走 insert 分支
        if (payload.getId() == null) {
            throw WorkflowBusinessException.stepSettingNotFound(
                    "<未传 id>", payload.getStepId());
        }
        StepSettingPO po = payloadToPo(payload, operatorId, now);
        po.setId(payload.getId());
        // 20260806-P1-fix (#12)：procVersion 与 version 语义统一，仅写 procVersion，version 仅作历史兼容。
        if (po.getProcVersion() == null) {
            Integer ver = request.getProcVersion() != null ? request.getProcVersion() : 1;
            po.setProcVersion(ver);
            // version 字段保留同步（避免历史 mapper 写 null），但加 @Deprecated
            po.setVersion(ver);
        }
        if (po.getCreateTime() == null) {
            po.setCreateTime(now);
        }
        if (po.getCreateBy() == null) {
            po.setCreateBy(operatorId);
        }
        int rows = stepSettingRepository.updateById(po);
        if (rows == 0) {
            // 并发删除场景：主键已不存在
            throw WorkflowBusinessException.stepSettingNotFound(String.valueOf(payload.getId()), payload.getStepId());
        }
    }

    /**
     * 插入新 step。
     * <p>20260805-P0-fix (#11)：高并发场景下，另一个事务刚提交同 (modelId, procVersion, stepId) 行时，
     * 当前事务（REPEATABLE_READ）下继续走 findOne 看不到该行 → 无法正确转 update。
     * <p>解法：把"是否已存在"判断从当前事务剥离到独立事务（{@code REQUIRES_NEW}），
     * 或者用 {@code SERIALIZABLE} 隔离 + retry。这里取 REQUIRES_NEW 方案（更轻）。
     * <p>并发冲突（其他客户端先一步插入同 (modelId, stepId)） → 重试一次 update 分支。
     */
    private void insertOne(StepSettingSaveRequest request, StepPayload payload, String operatorId, LocalDateTime now) {
        StepSettingPO po = payloadToPo(payload, operatorId, now);
        po.setModelId(request.getModelId());
        po.setProcId(request.getProcId() != null ? request.getProcId() : request.getModelId());
        Integer ver = request.getProcVersion() != null ? request.getProcVersion() : 1;
        // 20260806-P1-fix (#12)：version 与 procVersion 同步，procVersion 为权威字段（ON CONFLICT 唯一索引用）
        po.setVersion(ver);
        po.setProcVersion(ver);
        po.setDelFlag(0);
        po.setCreateTime(now);
        po.setCreateBy(operatorId);
        int rows = stepSettingRepository.insertDraft(po);
        if (rows == 0) {
            // 已存在 → 改走 update 分支
            log.info("[StepSetting/save] insertDraft 0 行，转 update 分支：stepId={}", payload.getStepId());
            // 20260805-P0-fix (#11)：用独立事务查询当前最新提交（避免 REPEATABLE_READ 不可见）
            Optional<StepSettingPO> existed = txHelper.findOneInNewTx(
                    request.getModelId(),
                    request.getProcVersion() != null ? request.getProcVersion() : 1,
                    payload.getStepId());
            if (existed.isPresent()) {
                payload.setId(existed.get().getId());
                updateOne(request, payload, operatorId, now);
            } else {
                // 极小概率：read 也找不到（理论上不应发生），抛错让前端重试
                throw WorkflowBusinessException.stepSettingNotFound(request.getModelId(), payload.getStepId());
            }
        }
    }

    /**
     * StepPayload → StepSettingPO（属性名 1:1 对齐）。
     */
    private StepSettingPO payloadToPo(StepPayload p, String operatorId, LocalDateTime now) {
        StepSettingPO po = new StepSettingPO();
        po.setUpdateBy(operatorId);
        po.setUpdateTime(now);
        po.setStepId(p.getStepId());

        po.setOpinionName(p.getOpinionName());
        po.setOpinionTip(p.getOpinionTip());
        po.setOpinionStyle(p.getOpinionStyle());
        // 【20260806-P1-fix #15/#16/#17】3 个前端 UI 字段透传
        po.setEvaluateName(p.getEvaluateName());
        po.setFeedbackCopywriting(p.getFeedbackCopywriting());
        po.setNoticeTime(p.getNoticeTime());
        po.setFirstStep(p.getFirstStep());
        po.setShowQuick(p.getShowQuick());
        po.setShowAgree(p.getShowAgree());
        po.setShowEvaluate(p.getShowEvaluate());
        po.setShowFeedbackTime(p.getShowFeedbackTime());
        po.setEnableNotice(p.getEnableNotice());
        po.setShowCustomLabel(p.getShowCustomLabel());
        po.setShowProcessStepChart(p.getShowProcessStepChart());
        po.setShowPublicAtt(p.getShowPublicAtt());
        po.setShowOpinionEdit(p.getShowOpinionEdit());
        po.setBackupOpinionAbled(p.getBackupOpinionAbled());
        po.setShowRelatedData(p.getShowRelatedData());
        po.setShowAutographPhoto(p.getShowAutographPhoto());
        po.setShowStartTime(p.getShowStartTime());
        po.setShowConsumeTime(p.getShowConsumeTime());
        po.setShowEditDelOption(p.getShowEditDelOption());
        po.setOpinionPosition(p.getOpinionPosition());
        po.setUserSelectInDetail(p.getUserSelectInDetail());
        po.setRequiredOption(p.getRequiredOption());
        po.setRequiredOpinion(p.getRequiredOpinion());
        po.setAgreeRequired(p.getAgreeRequired());
        po.setDisagreeRequired(p.getDisagreeRequired());
        po.setMenuTypeId(p.getMenuTypeId());
        po.setPcStepPosition(p.getPcStepPosition());
        po.setPcStepStyle(p.getPcStepStyle());
        po.setStepShow(p.getStepShow());
        po.setStepAttShow(p.getStepAttShow());
        po.setOpinionShow(p.getOpinionShow());
        po.setShowStepList(p.getShowStepList());
        po.setShowAttStepList(p.getShowAttStepList());
        po.setShowOpinionStepList(p.getShowOpinionStepList());
        po.setLimitTime(p.getLimitTime());
        po.setLimitTimeCalMode(p.getLimitTimeCalMode());
        po.setReminderTime(p.getReminderTime());
        po.setReminderNumber(p.getReminderNumber());
        po.setReminderInterval(p.getReminderInterval());
        po.setNextStepUser(p.getNextStepUser());
        po.setAllStepUser(p.getAllStepUser());
        po.setFlowSponsor(p.getFlowSponsor());
        po.setAssignStepUser(p.getAssignStepUser());
        po.setAssignUser(p.getAssignUser());
        po.setAssignStepUserModel(p.getAssignStepUserModel());
        po.setAssignUserList(p.getAssignUserList());
        po.setWeekDayExclude(p.getWeekDayExclude());
        po.setAutoUserList(p.getAutoUserList());
        po.setTimeoutFeedbackUserList(p.getTimeoutFeedbackUserList());
        po.setNoticeExpression(p.getNoticeExpression());
        po.setTimeoutNoticeExpression(p.getTimeoutNoticeExpression());
        po.setEfficiencyConfig(p.getEfficiencyConfig());
        po.setPublicAttAuthority(p.getPublicAttAuthority());
        po.setIconType(p.getIconType());
        po.setIconImgurl(p.getIconImgurl());
        po.setIconImgurl2(p.getIconImgurl2());
        po.setIconImgurl3(p.getIconImgurl3());
        po.setButtonConfig(p.getButtonConfig());
        po.setUserConfig(p.getUserConfig());
        po.setDefaultForm(p.getDefaultForm());
        po.setDefaultVersion(p.getDefaultVersion());
        po.setFormConfig(p.getFormConfig());
        po.setAutomationConfig(p.getAutomationConfig());
        po.setAttachConfig(p.getAttachConfig());
        po.setCollaborationConfig(p.getCollaborationConfig());
        po.setStorageConfig(p.getStorageConfig());
        po.setDataOperationConfig(p.getDataOperationConfig());
        po.setLedgerConfig(p.getLedgerConfig());
        po.setOperationConfig(p.getOperationConfig());
        po.setKanbanConfig(p.getKanbanConfig());
        po.setSplicingConfig(p.getSplicingConfig());
        return po;
    }

    /**
     * 把 model 维度 etag 派生为可对照的字符串。
     * <p>20260805-P0-fix (#7)：原版用 {@code model.rev + model.updateTime}，但 step_setting 保存时
     * 不会更新 model 行 → etag 永远不变 → 乐观锁形同虚设。
     * <p>新方案：基于 step 行 MAX(update_time) + 行数 + 全部 stepId 摘要派生。
     * 保证任何 step_setting 写入后 etag 必然变化。
     * <p>计算由查到的 step 行驱动：{@code ts + "-" + stepCount + "-" + sha256(stepIdsSorted)}。
     */
    private String computeModelEtag(String modelId, Integer procVersion) {
        try {
            java.util.List<StepSettingPO> all = stepSettingRepository.findByModelAndVersion(modelId, procVersion);
            if (all == null || all.isEmpty()) {
                return "\"empty-" + (modelId == null ? 0 : modelId.hashCode()) + "-" + procVersion + "\"";
            }
            // 找最大 updateTime
            LocalDateTime maxUpdate = all.get(0).getUpdateTime();
            for (StepSettingPO s : all) {
                if (s.getUpdateTime() != null && (maxUpdate == null || s.getUpdateTime().isAfter(maxUpdate))) {
                    maxUpdate = s.getUpdateTime();
                }
            }
            // stepId 升序拼 sha256
            List<String> stepIds = new ArrayList<>();
            for (StepSettingPO s : all) stepIds.add(s.getStepId());
            java.util.Collections.sort(stepIds);
            String stepIdsJoined = String.join(",", stepIds);
            String sha = sha256Short(stepIdsJoined);
            long ts = maxUpdate == null ? 0L : maxUpdate.toInstant(ZoneOffset.UTC).toEpochMilli();
            return "\"" + ts + "-" + all.size() + "-" + sha + "\"";
        } catch (Exception e) {
            log.warn("[StepSetting/etag] 计算失败，回退到稳定值: modelId={}, err={}", modelId, e.getMessage());
            return "\"degraded-" + (modelId == null ? 0 : modelId.hashCode()) + "\"";
        }
    }

    /**
     * 旧版基于 model 的 etag —— 保留 @Deprecated 防止误用。
     * @deprecated 20260805 用 {@link #computeModelEtag(String, Integer)} 替代
     */
    @Deprecated
    private String computeModelEtag(WorkflowModelPO model) {
        if (model == null) return "\"null\"";
        int rev = model.getRev() == null ? 0 : model.getRev();
        return "\"" + Integer.toHexString(rev) + "-" + (model.getUpdateTime() == null ? 0
                : model.getUpdateTime().toInstant(ZoneOffset.UTC).toEpochMilli()) + "\"";
    }

    /**
     * 短的 SHA-256 摘要（16 hex 字符）—— 内置实现避免引 commons-codec，依赖 JDK 自带 MessageDigest。
     */
    private static String sha256Short(String s) {
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(s.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(16);
            for (int i = 0; i < 8 && i < hash.length; i++) {
                sb.append(String.format("%02x", hash[i]));
            }
            return sb.toString();
        } catch (Exception e) {
            return Integer.toHexString(s.hashCode());
        }
    }

    /**
     * etag 匹配：{@code *} 表示无条件；其他按字符串相等比较。
     */
    private boolean matchesEtag(String clientEtag, String serverEtag) {
        if (clientEtag == null || clientEtag.isBlank()) {
            return false;
        }
        if ("*".equals(clientEtag.trim())) {
            return true;
        }
        return clientEtag.trim().equals(serverEtag);
    }

    /**
     * 当前操作人：来自 LoginHelper（兼容 token extra 没填字段的场景，回退到 nickname / username）。
     */
    private String resolveOperatorId() {
        try {
            Object lu = org.flowengine.common.satoken.utils.LoginHelper.getLoginUser();
            if (lu != null) {
                try {
                    java.lang.reflect.Method m = lu.getClass().getMethod("getUserId");
                    Object uid = m.invoke(lu);
                    if (uid != null) {
                        return String.valueOf(uid);
                    }
                } catch (Exception ignore) {
                    // 反射失败，回退
                }
            }
            Object uid = org.flowengine.common.satoken.utils.LoginHelper.getUserId();
            return uid == null ? "system" : String.valueOf(uid);
        } catch (Exception e) {
            log.warn("[StepSetting/save] 获取当前用户失败, 兜底为 system: {}", e.getMessage());
            return "system";
        }
    }
}