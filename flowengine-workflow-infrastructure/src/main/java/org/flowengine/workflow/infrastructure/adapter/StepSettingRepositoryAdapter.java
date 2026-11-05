package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.domain.model.definition.StepSetting;
import org.flowengine.workflow.domain.repository.StepSettingRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepSettingLegacyMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepSettingPO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 步骤配置仓储适配器 —— 包装 StepSettingLegacyMapper，完成 PO 与领域模型的双向转换。
 *
 * <p>原 application 层 StepSettingLegacyRepository 的全部逻辑下沉到此类，
 * application 层改为注入 StepSettingRepository 端口，不再直接依赖 Mapper/PO。
 *
 * <p>异常处理策略：<b>读写删复制全路径都必须把 SQL 异常抛出</b>
 * （写路径 2026-10-13 修正，读路径 2026-10-16 补齐）。
 * 原因：此前写路径返回 0，Service 层据此判定"行不存在"并抛 STEP_SETTING_NOT_FOUND；
 * 读路径返回空集合/空 Optional/null，前端只显示"没有配置过"。两种情况下真实的数据库错误
 * （如 PG 22001 值太长）都被降级成 WARN 日志，前端只收到与真实原因无关的文案，排查成本极高。
 * 更严重的是 PG 事务在首个 SQL 失败后已 aborted，后续语句只会报 25P02
 * "当前事务被终止"，把一个明确的首因变成级联噪音。
 *
 * @author 陈伟华
 * @date 2026-09-04
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class StepSettingRepositoryAdapter implements StepSettingRepository {

    private final StepSettingLegacyMapper mapper;

    /**
     * 20261105-chenweihua：一次保存会逐 step 调用写方法，若每次都回表解析版本归属，
     * 会把一次批量写放大成 N 次额外查询。模型行与版本号的映射在行创建后即固定，
     * 短 TTL 足以覆盖"刚发布新版本"的窗口。
     */
    private static final long VERSION_RESOLVE_TTL_MS = 60_000L;
    private final ConcurrentHashMap<String, ResolvedModelId> versionResolveCache = new ConcurrentHashMap<>();

    private record ResolvedModelId(String value, long expireAt) {}

    /**
     * 20261105-chenweihua：把 (modelId, procVersion) 归一到真正承载该版本配置的模型行 ID。
     *
     * <p>编辑器切换版本时只改 procVersion，modelId 仍是最新版本那行的 ID；两者组合在
     * fe_wf_step_setting_legacy 里没有任何行，读会 404、写会在错误的 model_id 下另起一份配置，
     * 而运行实例始终按自己的 modelid 读，三端口径因此分裂。归一放在仓储层，应用层的
     * etag / 缓存键 / SSE 事件仍沿用请求原始 modelId，无需改动任何调用方。
     *
     * <p>模型行已被合并或删除的历史版本，回退到步骤配置表反查真实归属。
     */
    private String resolveModelId(String modelId, Integer procVersion) {
        if (isBlank(modelId) || procVersion == null || !modelId.chars().allMatch(Character::isDigit)) {
            return modelId;
        }
        String cacheKey = modelId + ':' + procVersion;
        long now = System.currentTimeMillis();
        ResolvedModelId cached = versionResolveCache.get(cacheKey);
        if (cached != null && cached.expireAt() > now) {
            return cached.value();
        }
        long id = Long.parseLong(modelId);
        Long versionRowId = mapper.selectVersionModelId(id, procVersion);
        String resolved = versionRowId != null
                ? String.valueOf(versionRowId)
                : mapper.selectVersionModelIdFromSettings(id, procVersion);
        if (isBlank(resolved)) {
            resolved = modelId;
        }
        versionResolveCache.put(cacheKey, new ResolvedModelId(resolved, now + VERSION_RESOLVE_TTL_MS));
        return resolved;
    }

    /** 20261105-chenweihua：写路径同步归一物理归属，proc_id 与 model_id 保持同口径。 */
    private void applyResolvedModelId(StepSetting setting) {
        if (setting == null || isBlank(setting.getModelId()) || setting.getProcVersion() == null) {
            return;
        }
        String resolved = resolveModelId(setting.getModelId(), setting.getProcVersion());
        if (!resolved.equals(setting.getModelId())) {
            setting.setModelId(resolved);
            setting.setProcId(resolved);
        }
    }

    /**
     * 20261105-chenweihua：复制源按「配置实际挂在哪个模型行」解析，不能套用目标侧的
     * (modelKey, 版本) 归一 —— 草稿与发布行常共享 modelKey 和版本号，归一会把 src
     * 折成 tgt，复制退化成自我复制，草稿阶段保存的配置永远带不过来。
     */
    private String resolveSourceModelId(String modelId, Integer procVersion) {
        if (isBlank(modelId) || procVersion == null || !modelId.chars().allMatch(Character::isDigit)) {
            return modelId;
        }
        String resolved = mapper.selectVersionModelIdFromSettings(Long.parseLong(modelId), procVersion);
        return isBlank(resolved) ? modelId : resolved;
    }

    // ============================================================
    // 单条查询
    // ============================================================

    @Override
    public Optional<StepSetting> findOne(String modelId, Integer procVersion, String stepId) {
        if (isBlank(modelId) || procVersion == null || isBlank(stepId)) {
            return Optional.empty();
        }
        // 2026-10-16：读路径不再吞异常。返回 empty 只表示"该版本下没有这条步骤配置"，
        // SQL 失败必须抛出，让调用方能区分"没有配置"与"SQL 失败"。
        StepSettingPO po = mapper.selectByModelVersionAndStepId(
                resolveModelId(modelId, procVersion), procVersion, stepId);
        return Optional.ofNullable(toDomain(po));
    }

    @Override
    public Optional<StepSetting> findLatest(String modelId, String stepId) {
        if (isBlank(modelId) || isBlank(stepId)) {
            return Optional.empty();
        }
        // 2026-10-16：读路径不再吞异常（同 findOne）。返回 empty 只代表"没有配过"，
        // SQL 失败必须抛出，让调用方能区分"没有配置"与"SQL 失败"。
        StepSettingPO po = mapper.selectLatestByModelIdAndStepId(modelId, stepId);
        return Optional.ofNullable(toDomain(po));
    }

    // ============================================================
    // 批量查询
    // ============================================================

    @Override
    public List<StepSetting> listByModelVersion(String modelId, Integer procVersion) {
        if (isBlank(modelId) || procVersion == null) return Collections.emptyList();
        // 2026-10-16：读路径不再吞异常。空集合只表示"该版本没有配置任何步骤"，
        // SQL 失败必须抛出，让调用方能区分"没有配置"与"SQL 失败"。
        List<StepSettingPO> list = mapper.listByModelVersion(
                resolveModelId(modelId, procVersion), procVersion);
        return toDomainList(list);
    }

    @Override
    public List<StepSetting> listActive(String modelId) {
        if (isBlank(modelId)) return Collections.emptyList();
        Integer maxVer = maxProcVersion(modelId);
        if (maxVer == null) return Collections.emptyList();
        return listByModelVersion(modelId, maxVer);
    }

    @Override
    public List<StepSetting> listByModelVersionAndStepIds(String modelId, Integer procVersion, List<String> stepIds) {
        if (isBlank(modelId) || procVersion == null) return Collections.emptyList();
        // 2026-10-16：读路径不再吞异常（同 listByModelVersion）。
        List<StepSettingPO> list = mapper.selectByModelVersionAndStepIds(
                resolveModelId(modelId, procVersion), procVersion, stepIds);
        return toDomainList(list);
    }

    @Override
    public List<String> listActiveStepIds(String modelId) {
        if (isBlank(modelId)) return Collections.emptyList();
        // 2026-10-16：读路径不再吞异常（同 listByModelVersion）。
        List<String> list = mapper.listActiveStepIds(modelId);
        return list == null ? Collections.emptyList() : list;
    }

    /**
     * 20261016-chenweihua：按版本列 stepId，避免 {@link #listActiveStepIds(String)}
     * 用 MAX(proc_version) 聚合全版本并集导致跨版本串配置。
     */
    @Override
    public List<String> listActiveStepIds(String modelId, Integer procVersion) {
        if (isBlank(modelId) || procVersion == null) return Collections.emptyList();
        List<String> list = mapper.listActiveStepIdsByVersion(
                resolveModelId(modelId, procVersion), procVersion);
        return list == null ? Collections.emptyList() : list;
    }

    @Override
    public List<StepSetting> findByModelAndVersion(String modelId, Integer procVersion) {
        if (isBlank(modelId) || procVersion == null) {
            return Collections.emptyList();
        }
        // 2026-10-16：读路径不再吞异常（同 listByModelVersion）。
        List<StepSettingPO> list = mapper.listByModelVersion(
                resolveModelId(modelId, procVersion), procVersion);
        return toDomainList(list);
    }

    // ============================================================
    // 写操作
    // ============================================================

    @Override
    public int insertDraft(StepSetting stepSetting) {
        if (stepSetting == null || isBlank(stepSetting.getModelId()) || isBlank(stepSetting.getStepId())) return 0;
        if (stepSetting.getDelFlag() == null) stepSetting.setDelFlag(0);
        if (stepSetting.getProcVersion() == null) stepSetting.setProcVersion(1);
        // 2026-10-13：写路径不再吞异常。返回值 0 只表示"ON CONFLICT DO NOTHING 未插入"
        //（即该 (model_id, proc_version, step_id) 已存在），这是 Service 转更新分支的唯一依据。
        applyResolvedModelId(stepSetting);
        int n = mapper.insertDraft(toPO(stepSetting));
        log.debug("[StepSetting] insertDraft: modelId={}, procVersion={}, stepId={}, rows={}",
                stepSetting.getModelId(), stepSetting.getProcVersion(), stepSetting.getStepId(), n);
        return n;
    }

    @Override
    public int updateById(StepSetting stepSetting) {
        if (stepSetting == null || stepSetting.getId() == null) return 0;
        // 2026-10-13：同上，写路径 SQL 异常直接抛出，让 Service 能区分
        // "影响 0 行（并发删除）" 与 "SQL 本身失败"。
        applyResolvedModelId(stepSetting);
        int n = mapper.updateById(toPO(stepSetting));
        log.debug("[StepSetting] updateById: id={}, stepId={}, rows={}",
                stepSetting.getId(), stepSetting.getStepId(), n);
        return n;
    }

    @Override
    public int batchUpsert(List<StepSetting> stepSettings) {
        if (stepSettings == null || stepSettings.isEmpty()) return 0;
        // 2026-10-13：写路径不再吞异常（与 insertDraft / updateById 一致）。
        stepSettings.forEach(this::applyResolvedModelId);
        List<StepSettingPO> pos = stepSettings.stream().map(StepSettingRepositoryAdapter::toPO).collect(Collectors.toList());
        int n = mapper.batchUpsert(pos);
        log.debug("[StepSetting] batchUpsert: size={}, rows={}", stepSettings.size(), n);
        return n;
    }

    @Override
    public int softDelete(String modelId, Integer procVersion, String stepId) {
        if (isBlank(modelId) || procVersion == null || isBlank(stepId)) return 0;
        // 2026-10-16：删路径不再吞异常（同 2026-10-13 写路径口径）。返回 0 只表示
        // "没有匹配到行"，SQL 失败必须抛出，让调用方能区分"没有配置"与"SQL 失败"。
        int n = mapper.softDelete(resolveModelId(modelId, procVersion), procVersion, stepId);
        log.debug("[StepSetting] softDelete: modelId={}, procVersion={}, stepId={}, rows={}",
                modelId, procVersion, stepId, n);
        return n;
    }

    @Override
    public int hardDeleteByModelId(String modelId) {
        if (isBlank(modelId)) return 0;
        // 2026-10-16：删路径不再吞异常（同 softDelete）。
        int n = mapper.hardDeleteByModelId(modelId);
        log.info("[StepSetting] hardDeleteByModelId: modelId={}, rows={}", modelId, n);
        return n;
    }

    @Override
    public int hardDeleteByModelVersion(String modelId, Integer procVersion) {
        if (isBlank(modelId) || procVersion == null) return 0;
        // 2026-10-16：删路径不再吞异常（同 softDelete）。
        int n = mapper.hardDeleteByModelVersion(resolveModelId(modelId, procVersion), procVersion);
        log.info("[StepSetting] hardDeleteByModelVersion: modelId={}, procVersion={}, rows={}",
                modelId, procVersion, n);
        return n;
    }

    @Override
    public int copyFromVersion(String srcModelId, Integer srcProcVersion,
                               String targetModelId, Integer targetProcVersion,
                               String operatorId) {
        if (isBlank(srcModelId) || srcProcVersion == null
                || isBlank(targetModelId) || targetProcVersion == null) {
            return 0;
        }
        // 2026-10-16：复制路径不再吞异常（同软删除口径）。返回 0 只表示"源版本没有可复制的配置"，
        // SQL 失败必须抛出，让调用方能区分"没有配置"与"SQL 失败"。
        int n = mapper.copyFromVersion(resolveSourceModelId(srcModelId, srcProcVersion), srcProcVersion,
                resolveModelId(targetModelId, targetProcVersion), targetProcVersion,
                operatorId == null ? "system" : operatorId);
        log.info("[StepSetting] copyFromVersion: src=({},{}), tgt=({},{}), operator={}, rows={}",
                srcModelId, srcProcVersion, targetModelId, targetProcVersion, operatorId, n);
        return n;
    }

    // ============================================================
    // 杂项
    // ============================================================

    @Override
    public Integer maxProcVersion(String modelId) {
        if (isBlank(modelId)) return null;
        // 2026-10-16：读路径不再吞异常。返回 null 只表示"该模型一个版本都没有"，
        // SQL 失败必须抛出，让调用方能区分"没有配置"与"SQL 失败"。
        Integer result = mapper.maxProcVersionByModelId(modelId);
        log.debug("[StepSetting] maxProcVersion modelId={} -> {}", modelId, result);
        return result;
    }

    @Override
    public LocalDateTime maxUpdateTime(String modelId) {
        if (isBlank(modelId)) return null;
        // 2026-10-16：读路径不再吞异常（同 maxProcVersion）。返回 null 只表示"没有配置过"。
        return mapper.maxUpdateTimeByModelId(modelId);
    }

    @Override
    public LocalDateTime maxUpdateTimeByVersion(String modelId, Integer procVersion) {
        if (isBlank(modelId)) return null;
        if (procVersion == null) {
            log.debug("[StepSetting] maxUpdateTimeByVersion procVersion=null, 回退到跨版本查询");
            return maxUpdateTime(modelId);
        }
        // 2026-10-16：读路径不再吞异常（同 maxProcVersion）。返回 null 只表示"没有配置过"。
        return mapper.maxUpdateTimeByModelAndVersion(
                resolveModelId(modelId, procVersion), procVersion);
    }

    // ============================================================
    // PO <-> domain 转换
    // ============================================================

    private static StepSetting toDomain(StepSettingPO po) {
        if (po == null) return null;
        return StepSetting.builder()
                .id(po.getId())
                .modelId(po.getModelId())
                .procId(po.getProcId())
                .version(po.getVersion())
                .procVersion(po.getProcVersion())
                .delFlag(po.getDelFlag())
                .createBy(po.getCreateBy())
                .createTime(po.getCreateTime())
                .updateBy(po.getUpdateBy())
                .updateTime(po.getUpdateTime())
                .stepId(po.getStepId())
                .defaultForm(po.getDefaultForm())
                .defaultVersion(po.getDefaultVersion())
                .evaluateName(po.getEvaluateName())
                .feedbackCopywriting(po.getFeedbackCopywriting())
                .noticeTime(po.getNoticeTime())
                .firstStep(po.getFirstStep())
                .opinionName(po.getOpinionName())
                .opinionTip(po.getOpinionTip())
                .opinionStyle(po.getOpinionStyle())
                .showQuick(po.getShowQuick())
                .showAgree(po.getShowAgree())
                .showEvaluate(po.getShowEvaluate())
                .showFeedbackTime(po.getShowFeedbackTime())
                .enableNotice(po.getEnableNotice())
                .showCustomLabel(po.getShowCustomLabel())
                .showProcessStepChart(po.getShowProcessStepChart())
                .showPublicAtt(po.getShowPublicAtt())
                .showOpinionEdit(po.getShowOpinionEdit())
                .backupOpinionAbled(po.getBackupOpinionAbled())
                .showRelatedData(po.getShowRelatedData())
                .showAutographPhoto(po.getShowAutographPhoto())
                .showStartTime(po.getShowStartTime())
                .showConsumeTime(po.getShowConsumeTime())
                .showEditDelOption(po.getShowEditDelOption())
                .opinionPosition(po.getOpinionPosition())
                .userSelectInDetail(po.getUserSelectInDetail())
                .requiredOption(po.getRequiredOption())
                .requiredOpinion(po.getRequiredOpinion())
                .agreeRequired(po.getAgreeRequired())
                .disagreeRequired(po.getDisagreeRequired())
                .menuTypeId(po.getMenuTypeId())
                .pcStepPosition(po.getPcStepPosition())
                .pcStepStyle(po.getPcStepStyle())
                .stepShow(po.getStepShow())
                .stepAttShow(po.getStepAttShow())
                .opinionShow(po.getOpinionShow())
                .showStepList(po.getShowStepList())
                .showAttStepList(po.getShowAttStepList())
                .showOpinionStepList(po.getShowOpinionStepList())
                .limitTime(po.getLimitTime())
                .limitTimeCalMode(po.getLimitTimeCalMode())
                .reminderTime(po.getReminderTime())
                .reminderNumber(po.getReminderNumber())
                .reminderInterval(po.getReminderInterval())
                .nextStepUser(po.getNextStepUser())
                .allStepUser(po.getAllStepUser())
                .flowSponsor(po.getFlowSponsor())
                .assignStepUser(po.getAssignStepUser())
                .assignUser(po.getAssignUser())
                .assignStepUserModel(po.getAssignStepUserModel())
                .assignUserList(po.getAssignUserList())
                .weekDayExclude(po.getWeekDayExclude())
                .autoUserList(po.getAutoUserList())
                .timeoutFeedbackUserList(po.getTimeoutFeedbackUserList())
                .noticeExpression(po.getNoticeExpression())
                .timeoutNoticeExpression(po.getTimeoutNoticeExpression())
                .efficiencyConfig(po.getEfficiencyConfig())
                .publicAttAuthority(po.getPublicAttAuthority())
                .iconType(po.getIconType())
                .iconImgurl(po.getIconImgurl())
                .iconImgurl2(po.getIconImgurl2())
                .iconImgurl3(po.getIconImgurl3())
                .buttonConfig(po.getButtonConfig())
                .userConfig(po.getUserConfig())
                .formConfig(po.getFormConfig())
                .automationConfig(po.getAutomationConfig())
                .attachConfig(po.getAttachConfig())
                .collaborationConfig(po.getCollaborationConfig())
                .storageConfig(po.getStorageConfig())
                .dataOperationConfig(po.getDataOperationConfig())
                .ledgerConfig(po.getLedgerConfig())
                .operationConfig(po.getOperationConfig())
                .kanbanConfig(po.getKanbanConfig())
                .splicingConfig(po.getSplicingConfig())
                .startEventConfig(po.getStartEventConfig())
                .build();
    }

    private static StepSettingPO toPO(StepSetting s) {
        if (s == null) return null;
        StepSettingPO po = new StepSettingPO();
        po.setId(s.getId());
        po.setModelId(s.getModelId());
        po.setProcId(s.getProcId());
        po.setVersion(s.getVersion());
        po.setProcVersion(s.getProcVersion());
        po.setDelFlag(s.getDelFlag());
        po.setCreateBy(s.getCreateBy());
        po.setCreateTime(s.getCreateTime());
        po.setUpdateBy(s.getUpdateBy());
        po.setUpdateTime(s.getUpdateTime());
        po.setStepId(s.getStepId());
        po.setDefaultForm(s.getDefaultForm());
        po.setDefaultVersion(s.getDefaultVersion());
        po.setEvaluateName(s.getEvaluateName());
        po.setFeedbackCopywriting(s.getFeedbackCopywriting());
        po.setNoticeTime(s.getNoticeTime());
        po.setFirstStep(s.getFirstStep());
        po.setOpinionName(s.getOpinionName());
        po.setOpinionTip(s.getOpinionTip());
        po.setOpinionStyle(s.getOpinionStyle());
        po.setShowQuick(s.getShowQuick());
        po.setShowAgree(s.getShowAgree());
        po.setShowEvaluate(s.getShowEvaluate());
        po.setShowFeedbackTime(s.getShowFeedbackTime());
        po.setEnableNotice(s.getEnableNotice());
        po.setShowCustomLabel(s.getShowCustomLabel());
        po.setShowProcessStepChart(s.getShowProcessStepChart());
        po.setShowPublicAtt(s.getShowPublicAtt());
        po.setShowOpinionEdit(s.getShowOpinionEdit());
        po.setBackupOpinionAbled(s.getBackupOpinionAbled());
        po.setShowRelatedData(s.getShowRelatedData());
        po.setShowAutographPhoto(s.getShowAutographPhoto());
        po.setShowStartTime(s.getShowStartTime());
        po.setShowConsumeTime(s.getShowConsumeTime());
        po.setShowEditDelOption(s.getShowEditDelOption());
        po.setOpinionPosition(s.getOpinionPosition());
        po.setUserSelectInDetail(s.getUserSelectInDetail());
        po.setRequiredOption(s.getRequiredOption());
        po.setRequiredOpinion(s.getRequiredOpinion());
        po.setAgreeRequired(s.getAgreeRequired());
        po.setDisagreeRequired(s.getDisagreeRequired());
        po.setMenuTypeId(s.getMenuTypeId());
        po.setPcStepPosition(s.getPcStepPosition());
        po.setPcStepStyle(s.getPcStepStyle());
        po.setStepShow(s.getStepShow());
        po.setStepAttShow(s.getStepAttShow());
        po.setOpinionShow(s.getOpinionShow());
        po.setShowStepList(s.getShowStepList());
        po.setShowAttStepList(s.getShowAttStepList());
        po.setShowOpinionStepList(s.getShowOpinionStepList());
        po.setLimitTime(s.getLimitTime());
        po.setLimitTimeCalMode(s.getLimitTimeCalMode());
        po.setReminderTime(s.getReminderTime());
        po.setReminderNumber(s.getReminderNumber());
        po.setReminderInterval(s.getReminderInterval());
        po.setNextStepUser(s.getNextStepUser());
        po.setAllStepUser(s.getAllStepUser());
        po.setFlowSponsor(s.getFlowSponsor());
        po.setAssignStepUser(s.getAssignStepUser());
        po.setAssignUser(s.getAssignUser());
        po.setAssignStepUserModel(s.getAssignStepUserModel());
        po.setAssignUserList(s.getAssignUserList());
        po.setWeekDayExclude(s.getWeekDayExclude());
        po.setAutoUserList(s.getAutoUserList());
        po.setTimeoutFeedbackUserList(s.getTimeoutFeedbackUserList());
        po.setNoticeExpression(s.getNoticeExpression());
        po.setTimeoutNoticeExpression(s.getTimeoutNoticeExpression());
        po.setEfficiencyConfig(s.getEfficiencyConfig());
        po.setPublicAttAuthority(s.getPublicAttAuthority());
        po.setIconType(s.getIconType());
        po.setIconImgurl(s.getIconImgurl());
        po.setIconImgurl2(s.getIconImgurl2());
        po.setIconImgurl3(s.getIconImgurl3());
        po.setButtonConfig(s.getButtonConfig());
        po.setUserConfig(s.getUserConfig());
        po.setFormConfig(s.getFormConfig());
        po.setAutomationConfig(s.getAutomationConfig());
        po.setAttachConfig(s.getAttachConfig());
        po.setCollaborationConfig(s.getCollaborationConfig());
        po.setStorageConfig(s.getStorageConfig());
        po.setDataOperationConfig(s.getDataOperationConfig());
        po.setLedgerConfig(s.getLedgerConfig());
        po.setOperationConfig(s.getOperationConfig());
        po.setKanbanConfig(s.getKanbanConfig());
        po.setSplicingConfig(s.getSplicingConfig());
        // 【20261016】开始事件子配置：字段级穷举拷贝，漏一行即静默丢配置
        po.setStartEventConfig(s.getStartEventConfig());
        return po;
    }

    private static List<StepSetting> toDomainList(List<StepSettingPO> list) {
        if (list == null) return Collections.emptyList();
        return list.stream().map(StepSettingRepositoryAdapter::toDomain).collect(Collectors.toList());
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
