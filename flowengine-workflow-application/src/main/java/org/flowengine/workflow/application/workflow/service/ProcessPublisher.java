package org.flowengine.workflow.application.workflow.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.workflow.application.workflow.exception.WorkflowBusinessException;
import org.flowengine.workflow.domain.model.definition.ProcessDefinitionVersion;
import org.flowengine.workflow.domain.model.definition.WorkflowModel;
import org.flowengine.workflow.domain.repository.StepSettingRepository;
import org.flowengine.workflow.domain.repository.WorkflowModelRepository;
import org.flowengine.workflow.domain.model.definition.StepSetting;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 流程版本发布器。
 *
 * <p>本类负责 publish / fork 流程版本，核心是"克隆 model + 复制 stepSetting + 写快照 + 旧行降级"的事务。
 *
 * <p>PR #5 起：stepSetting 复制走 legacy 表（fe_wf_step_setting_legacy）的
 * {@link org.flowengine.workflow.domain.repository.StepSettingRepository#copyFromVersion}；
 * etag 通过内存版 {@link org.flowengine.workflow.application.workflow.service.stepsetting.StepSettingEtagCalculator}
 * 计算（不再依赖 v3_etag 表）。
 *
 * <p>关键约束：
 * <ul>
 *   <li>发布 = 一致性事务：克隆 model + 复制 stepSetting + 写快照 + 旧行降级</li>
 *   <li>已发布 version 的 stepSetting 拒绝 UPDATE（由 Service 层 etag + version-frozen 校验）</li>
 *   <li>快照行由 PG trigger fe_wf_process_definition_immutable 保护，禁止修改内容列</li>
 * </ul>
 *
 * @author weihua
 * @since 2026-08-05
 */
@Service
public class ProcessPublisher {

    private static final Logger log = LoggerFactory.getLogger(ProcessPublisher.class);

    /**
     * 20261014-A0-2 第 6 批：数据访问由 WorkflowModelMapper 收敛到领域端口 WorkflowModelRepository。
     */
    private final WorkflowModelRepository modelRepository;
    /**
     * PR #5 修复：v3 docRepo → legacy repository。
     */
    private final StepSettingRepository stepSettingRepository;
    private final ApplicationEventPublisher springEventPublisher;
    private final ObjectMapper objectMapper;

    public ProcessPublisher(WorkflowModelRepository modelRepository,
                             StepSettingRepository stepSettingRepository,
                             ApplicationEventPublisher springEventPublisher,
                             ObjectMapper objectMapper) {
        this.modelRepository = modelRepository;
        this.stepSettingRepository = stepSettingRepository;
        this.springEventPublisher = springEventPublisher;
        this.objectMapper = objectMapper;
    }

    /**
     * 发布当前草稿为新版本（POST /configs/publish）。
     *
     * @param modelKey   流程 model_key
     * @param operatorId 发布操作者 user_id
     * @param comment    提交说明
     */
    @Transactional(rollbackFor = Exception.class)
    public PublishResult publish(String modelKey, String operatorId, String comment) {
        // 1. 找当前 latest model.id
        WorkflowModel latest = modelRepository.findLatestByModelKey(modelKey).orElse(null);
        if (latest == null) {
            throw WorkflowBusinessException.procVersionNotFound(null, null);
        }
        Long oldModelId = latest.getId();
        int oldProcVersion = latest.getProcVersion() == null ? 1 : latest.getProcVersion();

        // 2. 计算新版本号 = max(同 model_key 下所有 proc_version) + 1
        Integer maxVersion = modelRepository.findMaxProcVersionByModelKey(modelKey);
        int newProcVersion = (maxVersion == null ? oldProcVersion : maxVersion) + 1;

        // 3. 校验：当前 model 必须是 draft，且存在至少一个 step 配置
        if (latest.getStatus() != null && !"draft".equalsIgnoreCase(latest.getStatus())) {
            throw new WorkflowBusinessException("PROC_NOT_DRAFT",
                "当前模型已发布/归档，禁止再次发布: status=" + latest.getStatus());
        }
        // 读源 model 下所有 step 配置（按 proc_version）
        List<StepSetting> currentSettings = stepSettingRepository.listByModelVersion(
                String.valueOf(oldModelId), oldProcVersion);
        if (currentSettings.isEmpty()) {
            throw new WorkflowBusinessException("PROC_NO_STEPS",
                "当前模型没有任何步骤配置，请先编辑后再发布");
        }

        // 4. 计算快照哈希（用 PO 列表序列化后 SHA-256）
        String snapshotHash = computeHash(currentSettings);

        // 5. 克隆 model 行 → 新行（proc_version=newProcVersion, latest=true, status=published）
        WorkflowModel newModel = cloneForPublish(latest, newProcVersion, operatorId);
        Long newModelId = modelRepository.insertReturningId(newModel);
        log.info("publish: cloned model. oldModelId={}, oldVersion={}, newModelId={}, newVersion={}",
            oldModelId, oldProcVersion, newModelId, newProcVersion);

        // 6. 复制 stepSetting 到新版本（走 legacy.copyFromVersion）
        int copied = stepSettingRepository.copyFromVersion(
                String.valueOf(oldModelId), oldProcVersion,
                String.valueOf(newModelId), newProcVersion,
                operatorId == null ? "system" : operatorId);
        if (copied != currentSettings.size()) {
            log.warn("publish: stepSetting 复制数量不匹配: expected={}, actual={}（可能因 ON CONFLICT DO NOTHING 部分跳过）",
                    currentSettings.size(), copied);
            // 不抛错：copyFromVersion 的 ON CONFLICT 语义允许"target 已存在则跳过"，这是预期行为
        }

        // 7. 写发布快照（fe_wf_process_definition）
        publishSnapshot(newModelId, modelKey, newProcVersion, currentSettings, snapshotHash, operatorId);

        // 8. 旧 model 行降级（latest=false, status=archived）
        modelRepository.updateStatus(oldModelId, "archived", operatorId);
        modelRepository.clearLatestVersion(modelKey, newModelId);

        // 9. 广播 PROC_PUBLISHED 通知前端刷新（v3 控制器已下线，无 WS 订阅者，仅 log）
        log.info("publish event: type=PROC_PUBLISHED, modelKey={}, newModelId={}, newVersion={}",
            modelKey, newModelId, newProcVersion);

        log.info("publish complete: modelKey={}, oldVersion={} -> newVersion={}, hash={}",
            modelKey, oldProcVersion, newProcVersion, snapshotHash);

        return new PublishResult(oldModelId, newModelId,
            oldProcVersion, newProcVersion, snapshotHash, comment);
    }

    /**
     * 把历史版本 fork 为新草稿（POST /configs/fork）。
     * <p>适用场景：用户想基于 v3 改个字段，又不想影响 v3 当前的发布态。
     *
     * @param srcModelId     源版本 modelId
     * @param srcProcVersion 源版本 proc_version
     * @param operatorId     操作者
     * @return 新草稿的 (modelId, procVersion)
     */
    @Transactional(rollbackFor = Exception.class)
    public ForkResult forkToDraft(Long srcModelId, Integer srcProcVersion, String operatorId) {
        // 1. 找源 model 行
        WorkflowModel src = modelRepository.findById(srcModelId).orElse(null);
        if (src == null) {
            throw WorkflowBusinessException.procVersionNotFound(srcModelId, srcProcVersion);
        }
        String modelKey = src.getModelKey();
        int srcVer = srcProcVersion == null ? 1 : srcProcVersion;

        // 2. 算新版本号
        Integer maxVersion = modelRepository.findMaxProcVersionByModelKey(modelKey);
        int newProcVersion = (maxVersion == null ? srcVer : maxVersion) + 1;

        // 3. 克隆 model 行（draft + latest=true）
        WorkflowModel newModel = cloneForDraft(src, newProcVersion, operatorId);
        Long newModelId = modelRepository.insertReturningId(newModel);

        // 4. 复制 stepSetting 到新版本（走 legacy.copyFromVersion）
        int copied = stepSettingRepository.copyFromVersion(
                String.valueOf(srcModelId), srcVer,
                String.valueOf(newModelId), newProcVersion,
                operatorId == null ? "system" : operatorId);

        // 5. 广播 VERSIONS_CHANGED（v3 控制器已下线，无 WS 订阅者，仅 log）
        log.info("fork event: type=VERSIONS_CHANGED, newModelId={}, newVersion={}",
            newModelId, newProcVersion);

        log.info("fork complete: srcModelId={}, srcVersion={} -> newModelId={}, newVersion={}, stepsCopied={}",
            srcModelId, srcVer, newModelId, newProcVersion, copied);

        return new ForkResult(srcModelId, newModelId, srcVer, newProcVersion);
    }

    // ============ 内部辅助 ============

    private WorkflowModel cloneForPublish(WorkflowModel src, int newVersion, String operatorId) {
        return WorkflowModel.builder()
                .modelKey(src.getModelKey())
                .modelName(src.getModelName())
                .bpmnXml(src.getBpmnXml())
                .categoryId(src.getCategoryId())
                .formJson(src.getFormJson())
                .formType(src.getFormType())
                .description(src.getDescription())
                .bpmnXmlHash(src.getBpmnXmlHash())
                .modelEditorJson(src.getModelEditorJson())
                .tenantId(src.getTenantId())
                .procVersion(newVersion)
                .latestVersion(true)
                .isDraft(false)
                .status("published")
                .publishedBy(operatorId)
                .publishedTime(LocalDateTime.now())
                .createBy(operatorId)
                .createTime(LocalDateTime.now())
                .updateBy(operatorId)
                .updateTime(LocalDateTime.now())
                .delFlag(0)
                .build();
    }

    private WorkflowModel cloneForDraft(WorkflowModel src, int newVersion, String operatorId) {
        return WorkflowModel.builder()
                .modelKey(src.getModelKey())
                .modelName(src.getModelName())
                .bpmnXml(src.getBpmnXml())
                .categoryId(src.getCategoryId())
                .formJson(src.getFormJson())
                .formType(src.getFormType())
                .description(src.getDescription())
                .bpmnXmlHash(src.getBpmnXmlHash())
                .modelEditorJson(src.getModelEditorJson())
                .tenantId(src.getTenantId())
                .procVersion(newVersion)
                .latestVersion(true)
                .isDraft(true)
                .status("draft")
                .publishedBy(null)
                .publishedTime(null)
                .createBy(operatorId)
                .createTime(LocalDateTime.now())
                .updateBy(operatorId)
                .updateTime(LocalDateTime.now())
                .delFlag(0)
                .build();
    }

    /**
     * 把发布快照写入 fe_wf_process_definition。
     * <p>用 service 层封装，避免 Service 内直接写 SQL。
     */
    private void publishSnapshot(Long newModelId, String modelKey, int newProcVersion,
                                  List<StepSetting> settings, String hash, String operatorId) {
        // 把全部 stepSetting 序列化为单个 JSON 数组
        try {
            String stepSettingsJson = objectMapper.writeValueAsString(settings);

            ProcessDefinitionVersion def = new ProcessDefinitionVersion();
            def.setModelId(newModelId);
            def.setModelKey(modelKey);
            def.setVersion(newProcVersion);
            def.setStepSettingsSnapshot(stepSettingsJson);
            def.setSnapshotHash(hash);
            def.setPublishedBy(operatorId);
            def.setPublishedTime(LocalDateTime.now());
            def.setDelFlag(0);
            // step_setting_revision_min/max 字段（v3.0 新增）—— 暂填 0
            // 实际实现可用 mapper 设置
            modelRepository.insertProcessDefinitionSnapshot(def);

            log.info("publishSnapshot inserted: modelId={}, version={}, hash={}",
                newModelId, newProcVersion, hash);
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw WorkflowBusinessException.internal("stepSetting 序列化失败：" + e.getMessage());
        }
    }

    /**
     * 计算 stepSetting 列表的 SHA-256 哈希（前 16 位）。
     */
    private String computeHash(List<StepSetting> settings) {
        try {
            String canonical = objectMapper.writeValueAsString(settings);
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(canonical.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 8; i++) {
                sb.append(String.format("%02x", digest[i]));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException | com.fasterxml.jackson.core.JsonProcessingException e) {
            throw WorkflowBusinessException.internal("快照哈希计算失败：" + e.getMessage());
        }
    }

    // ============ DTO ============

    public record PublishResult(Long oldModelId, Long newModelId,
                                 Integer oldProcVersion, Integer newProcVersion,
                                 String snapshotHash, String comment) {}

    public record ForkResult(Long srcModelId, Long newModelId,
                              Integer srcProcVersion, Integer newProcVersion) {}
}
