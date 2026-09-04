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
import java.util.stream.Collectors;

/**
 * 步骤配置仓储适配器 —— 包装 StepSettingLegacyMapper，完成 PO 与领域模型的双向转换。
 *
 * <p>原 application 层 StepSettingLegacyRepository 的全部逻辑下沉到此类，
 * application 层改为注入 StepSettingRepository 端口，不再直接依赖 Mapper/PO。
 *
 * <p>异常处理策略与原实现一致：Mapper 抛 SQL 异常时捕获后 log warn 返回空值，
 * 绝不把 SQL 异常冒泡到 application 层。
 *
 * @author 陈伟华
 * @date 2026-09-04
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class StepSettingRepositoryAdapter implements StepSettingRepository {

    private final StepSettingLegacyMapper mapper;

    // ============================================================
    // 单条查询
    // ============================================================

    @Override
    public Optional<StepSetting> findOne(String modelId, Integer procVersion, String stepId) {
        if (isBlank(modelId) || procVersion == null || isBlank(stepId)) {
            return Optional.empty();
        }
        try {
            StepSettingPO po = mapper.selectByModelVersionAndStepId(modelId, procVersion, stepId);
            return Optional.ofNullable(toDomain(po));
        } catch (Exception ex) {
            log.warn("[StepSetting] findOne SQL 异常: modelId={}, procVersion={}, stepId={}, err={}",
                    modelId, procVersion, stepId, ex.getMessage());
            return Optional.empty();
        }
    }

    @Override
    public Optional<StepSetting> findLatest(String modelId, String stepId) {
        if (isBlank(modelId) || isBlank(stepId)) {
            return Optional.empty();
        }
        try {
            StepSettingPO po = mapper.selectLatestByModelIdAndStepId(modelId, stepId);
            return Optional.ofNullable(toDomain(po));
        } catch (Exception ex) {
            log.warn("[StepSetting] findLatest SQL 异常: modelId={}, stepId={}, err={}",
                    modelId, stepId, ex.getMessage());
            return Optional.empty();
        }
    }

    // ============================================================
    // 批量查询
    // ============================================================

    @Override
    public List<StepSetting> listByModelVersion(String modelId, Integer procVersion) {
        if (isBlank(modelId) || procVersion == null) return Collections.emptyList();
        try {
            List<StepSettingPO> list = mapper.listByModelVersion(modelId, procVersion);
            return toDomainList(list);
        } catch (Exception ex) {
            log.warn("[StepSetting] listByModelVersion SQL 异常: modelId={}, procVersion={}, err={}",
                    modelId, procVersion, ex.getMessage());
            return Collections.emptyList();
        }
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
        try {
            List<StepSettingPO> list = mapper.selectByModelVersionAndStepIds(modelId, procVersion, stepIds);
            return toDomainList(list);
        } catch (Exception ex) {
            log.warn("[StepSetting] listByModelVersionAndStepIds SQL 异常: modelId={}, procVersion={}, err={}",
                    modelId, procVersion, ex.getMessage());
            return Collections.emptyList();
        }
    }

    @Override
    public List<String> listActiveStepIds(String modelId) {
        if (isBlank(modelId)) return Collections.emptyList();
        try {
            List<String> list = mapper.listActiveStepIds(modelId);
            return list == null ? Collections.emptyList() : list;
        } catch (Exception ex) {
            log.warn("[StepSetting] listActiveStepIds SQL 异常: modelId={}, err={}",
                    modelId, ex.getMessage());
            return Collections.emptyList();
        }
    }

    @Override
    public List<StepSetting> findByModelAndVersion(String modelId, Integer procVersion) {
        if (isBlank(modelId) || procVersion == null) {
            return Collections.emptyList();
        }
        try {
            List<StepSettingPO> list = mapper.listByModelVersion(modelId, procVersion);
            return toDomainList(list);
        } catch (Exception ex) {
            log.warn("[StepSetting] findByModelAndVersion SQL 异常: modelId={}, procVersion={}, err={}",
                    modelId, procVersion, ex.getMessage());
            return Collections.emptyList();
        }
    }

    // ============================================================
    // 写操作
    // ============================================================

    @Override
    public int insertDraft(StepSetting stepSetting) {
        if (stepSetting == null || isBlank(stepSetting.getModelId()) || isBlank(stepSetting.getStepId())) return 0;
        if (stepSetting.getDelFlag() == null) stepSetting.setDelFlag(0);
        if (stepSetting.getProcVersion() == null) stepSetting.setProcVersion(1);
        try {
            int n = mapper.insertDraft(toPO(stepSetting));
            log.debug("[StepSetting] insertDraft: modelId={}, procVersion={}, stepId={}, rows={}",
                    stepSetting.getModelId(), stepSetting.getProcVersion(), stepSetting.getStepId(), n);
            return n;
        } catch (Exception ex) {
            log.warn("[StepSetting] insertDraft SQL 异常: modelId={}, stepId={}, err={}",
                    stepSetting.getModelId(), stepSetting.getStepId(), ex.getMessage());
            return 0;
        }
    }

    @Override
    public int updateById(StepSetting stepSetting) {
        if (stepSetting == null || stepSetting.getId() == null) return 0;
        try {
            int n = mapper.updateById(toPO(stepSetting));
            log.debug("[StepSetting] updateById: id={}, stepId={}, rows={}",
                    stepSetting.getId(), stepSetting.getStepId(), n);
            return n;
        } catch (Exception ex) {
            log.warn("[StepSetting] updateById SQL 异常: id={}, stepId={}, err={}",
                    stepSetting.getId(), stepSetting.getStepId(), ex.getMessage());
            return 0;
        }
    }

    @Override
    public int batchUpsert(List<StepSetting> stepSettings) {
        if (stepSettings == null || stepSettings.isEmpty()) return 0;
        try {
            List<StepSettingPO> pos = stepSettings.stream().map(StepSettingRepositoryAdapter::toPO).collect(Collectors.toList());
            int n = mapper.batchUpsert(pos);
            log.debug("[StepSetting] batchUpsert: size={}, rows={}", stepSettings.size(), n);
            return n;
        } catch (Exception ex) {
            log.warn("[StepSetting] batchUpsert SQL 异常: size={}, err={}", stepSettings.size(), ex.getMessage());
            return 0;
        }
    }

    @Override
    public int softDelete(String modelId, Integer procVersion, String stepId) {
        if (isBlank(modelId) || procVersion == null || isBlank(stepId)) return 0;
        try {
            int n = mapper.softDelete(modelId, procVersion, stepId);
            log.debug("[StepSetting] softDelete: modelId={}, procVersion={}, stepId={}, rows={}",
                    modelId, procVersion, stepId, n);
            return n;
        } catch (Exception ex) {
            log.warn("[StepSetting] softDelete SQL 异常: err={}", ex.getMessage());
            return 0;
        }
    }

    @Override
    public int hardDeleteByModelId(String modelId) {
        if (isBlank(modelId)) return 0;
        try {
            int n = mapper.hardDeleteByModelId(modelId);
            log.info("[StepSetting] hardDeleteByModelId: modelId={}, rows={}", modelId, n);
            return n;
        } catch (Exception ex) {
            log.warn("[StepSetting] hardDeleteByModelId SQL 异常: modelId={}, err={}",
                    modelId, ex.getMessage());
            return 0;
        }
    }

    @Override
    public int hardDeleteByModelVersion(String modelId, Integer procVersion) {
        if (isBlank(modelId) || procVersion == null) return 0;
        try {
            int n = mapper.hardDeleteByModelVersion(modelId, procVersion);
            log.info("[StepSetting] hardDeleteByModelVersion: modelId={}, procVersion={}, rows={}",
                    modelId, procVersion, n);
            return n;
        } catch (Exception ex) {
            log.warn("[StepSetting] hardDeleteByModelVersion SQL 异常: err={}", ex.getMessage());
            return 0;
        }
    }

    @Override
    public int copyFromVersion(String srcModelId, Integer srcProcVersion,
                               String targetModelId, Integer targetProcVersion,
                               String operatorId) {
        if (isBlank(srcModelId) || srcProcVersion == null
                || isBlank(targetModelId) || targetProcVersion == null) {
            return 0;
        }
        try {
            int n = mapper.copyFromVersion(srcModelId, srcProcVersion, targetModelId, targetProcVersion,
                    operatorId == null ? "system" : operatorId);
            log.info("[StepSetting] copyFromVersion: src=({},{}), tgt=({},{}), operator={}, rows={}",
                    srcModelId, srcProcVersion, targetModelId, targetProcVersion, operatorId, n);
            return n;
        } catch (Exception ex) {
            log.warn("[StepSetting] copyFromVersion SQL 异常: src=({},{}), tgt=({},{}), err={}",
                    srcModelId, srcProcVersion, targetModelId, targetProcVersion, ex.getMessage());
            return 0;
        }
    }

    // ============================================================
    // 杂项
    // ============================================================

    @Override
    public Integer maxProcVersion(String modelId) {
        if (isBlank(modelId)) return null;
        try {
            Integer result = mapper.maxProcVersionByModelId(modelId);
            log.debug("[StepSetting] maxProcVersion modelId={} -> {}", modelId, result);
            return result;
        } catch (Exception ex) {
            log.warn("[StepSetting] maxProcVersion SQL 异常: modelId={}, err={}",
                    modelId, ex.getMessage());
            return null;
        }
    }

    @Override
    public LocalDateTime maxUpdateTime(String modelId) {
        if (isBlank(modelId)) return null;
        try {
            return mapper.maxUpdateTimeByModelId(modelId);
        } catch (Exception ex) {
            log.warn("[StepSetting] maxUpdateTime SQL 异常: modelId={}, err={}",
                    modelId, ex.getMessage());
            return null;
        }
    }

    @Override
    public LocalDateTime maxUpdateTimeByVersion(String modelId, Integer procVersion) {
        if (isBlank(modelId)) return null;
        if (procVersion == null) {
            log.debug("[StepSetting] maxUpdateTimeByVersion procVersion=null, 回退到跨版本查询");
            return maxUpdateTime(modelId);
        }
        try {
            return mapper.maxUpdateTimeByModelAndVersion(modelId, procVersion);
        } catch (Exception ex) {
            log.warn("[StepSetting] maxUpdateTimeByVersion SQL 异常: modelId={}, procVersion={}, err={}",
                    modelId, procVersion, ex.getMessage());
            return null;
        }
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
