package org.flowengine.workflow.application.workflow.converter;

import org.flowengine.workflow.application.workflow.vo.*;
import org.flowengine.workflow.application.workflow.dto.ProcessDefinitionDTO;
import org.flowengine.workflow.domain.model.instance.ProcessInstance;
import org.flowengine.workflow.infrastructure.workflow.persistence.*;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Mappings;
import org.mapstruct.factory.Mappers;

import java.util.List;

/**
 * PO到VO的转换器接口 - 使用MapStruct高性能转换
 */
@Mapper(componentModel = "spring")
public interface WorkflowPOConverter {

    WorkflowPOConverter INSTANCE = Mappers.getMapper(WorkflowPOConverter.class);

    // ========== MonitorStat PO/VO ==========
    MonitorStatVO toMonitorStatVO(MonitorStatPO po);
    List<MonitorStatVO> toMonitorStatVOList(List<MonitorStatPO> poList);

    // ========== InstTimingSubmit PO/VO ==========
    @Mappings({
        @Mapping(target = "procKey", ignore = true),
        @Mapping(target = "stepName", ignore = true),
        @Mapping(target = "targetUserId", ignore = true),
        @Mapping(target = "targetUserName", ignore = true),
        @Mapping(target = "submitType", ignore = true),
        @Mapping(target = "reason", source = "remark")
    })
    InstTimingSubmitVO toInstTimingSubmitVO(InstTimingSubmitPO po);
    List<InstTimingSubmitVO> toInstTimingSubmitVOList(List<InstTimingSubmitPO> poList);

    // ========== ShareStepConfig PO/VO ==========
    @Mappings({
        @Mapping(target = "configData", source = "stepConfig"),
        @Mapping(target = "configName", ignore = true),
        @Mapping(target = "status", ignore = true),
        @Mapping(target = "shareType", ignore = true)
    })
    ShareStepConfigVO toShareStepConfigVO(ShareStepConfigPO po);
    List<ShareStepConfigVO> toShareStepConfigVOList(List<ShareStepConfigPO> poList);

    // ========== Bookmark PO/VO ==========
    @Mappings({
        @Mapping(target = "userName", ignore = true),
        @Mapping(target = "procName", ignore = true)
    })
    BookmarkVO toBookmarkVO(WorkflowBookmarkPO po);
    List<BookmarkVO> toBookmarkVOList(List<WorkflowBookmarkPO> poList);

    /**
     * 2 第 6 批 DDD 分层整改：接收领域模型 WorkflowBookmark（WorkflowBookmarkRepository 端口出参）。
     * 字段映射与上方 toBookmarkVO(WorkflowBookmarkPO) 逐字对齐（userName/procName 无来源保持 null）。
     */
    default BookmarkVO toBookmarkVOFromDomain(
            org.flowengine.workflow.domain.model.workflow.WorkflowBookmark po) {
        if (po == null) {
            return null;
        }
        BookmarkVO vo = new BookmarkVO();
        vo.setId(po.getId());
        vo.setUserId(po.getUserId());
        vo.setInstId(po.getInstId());
        vo.setProcId(po.getProcId());
        vo.setBookmarkName(po.getBookmarkName());
        vo.setBookmarkUrl(po.getBookmarkUrl());
        vo.setBookmarkType(po.getBookmarkType());
        vo.setDescription(po.getDescription());
        vo.setCreateTime(po.getCreateTime());
        vo.setUpdateTime(po.getUpdateTime());
        vo.setDelFlag(po.getDelFlag());
        return vo;
    }

    default List<BookmarkVO> toBookmarkVOListFromDomain(
            List<org.flowengine.workflow.domain.model.workflow.WorkflowBookmark> poList) {
        if (poList == null) {
            return java.util.Collections.emptyList();
        }
        return poList.stream()
                .map(this::toBookmarkVOFromDomain)
                .collect(java.util.stream.Collectors.toList());
    }

    // ========== Attachment PO/VO ==========
    @Mappings({
        @Mapping(target = "attachmentId", source = "fileId"),
        @Mapping(target = "fileType", ignore = true)
    })
    AttachmentVO toAttachmentVO(AttachmentPO po);
    List<AttachmentVO> toAttachmentVOList(List<AttachmentPO> poList);

    /**
     * 2 第 6 批新增：接收领域模型 Attachment（AttachmentRepository 端口出参）。
     * <p>
     * 字段映射与上方 MapStruct 生成的 {@code toAttachmentVO(AttachmentPO)} 逐项对齐
     * （attachmentId←fileId，其余同名直传，fileType 不设值），
     * 让 AttachmentService 换用领域端口后前端拿到的 JSON 契约保持不变。
     * <p>
     * 上方旧的 PO 重载按约定保留，不删。
     */
    default AttachmentVO toAttachmentVOFromDomain(
            org.flowengine.workflow.domain.model.attachment.Attachment attachment) {
        if (attachment == null) {
            return null;
        }
        AttachmentVO vo = new AttachmentVO();
        vo.setAttachmentId(attachment.getFileId());
        vo.setId(attachment.getId());
        vo.setInstId(attachment.getInstId());
        vo.setProcId(attachment.getProcId());
        vo.setStepId(attachment.getStepId());
        vo.setFileName(attachment.getFileName());
        vo.setFileUrl(attachment.getFileUrl());
        vo.setFileSize(attachment.getFileSize());
        vo.setLoginName(attachment.getLoginName());
        vo.setUserName(attachment.getUserName());
        vo.setUploadTime(attachment.getUploadTime());
        vo.setCreateTime(attachment.getCreateTime());
        vo.setUpdateTime(attachment.getUpdateTime());
        vo.setDelFlag(attachment.getDelFlag());
        return vo;
    }

    // ========== Opinion PO/VO ==========
    // wfapi1 M3 批次：PO 版原名 toOpinionVO 与领域重载同名，api 层调用领域重载时
    // javac 需加载 OpinionPO（infra 已降 test scope）导致编译失败；改名 toOpinionVOFromPo
    // 消解同名重载，@Mappings 映射语义逐字不变（toOpinionVOList 按元素类型自动选用）。
    @Mappings({
        @Mapping(target = "attachmentUrl", ignore = true),
        @Mapping(target = "department", ignore = true),
        @Mapping(target = "startTime", ignore = true),
        @Mapping(target = "postTime", source = "createTime"),
        @Mapping(target = "progress", ignore = true),
        @Mapping(target = "efficiency", ignore = true),
        @Mapping(target = "delFlag", ignore = true),
        @Mapping(target = "score", ignore = true)
    })
    OpinionVO toOpinionVOFromPo(OpinionPO po);
    List<OpinionVO> toOpinionVOList(List<OpinionPO> poList);

    /**
     * 2 第 6 批新增：接收领域模型 Opinion（OpinionRepository 端口出参）。
     */
    @Mappings({
        @Mapping(target = "attachmentUrl", ignore = true),
        @Mapping(target = "department", ignore = true),
        @Mapping(target = "startTime", ignore = true),
        @Mapping(target = "postTime", source = "createTime"),
        @Mapping(target = "progress", ignore = true),
        @Mapping(target = "efficiency", ignore = true),
        @Mapping(target = "delFlag", ignore = true),
        @Mapping(target = "score", ignore = true)
    })
    OpinionVO toOpinionVO(org.flowengine.workflow.domain.model.opinion.Opinion opinion);
    List<OpinionVO> toOpinionVOListFromDomain(List<org.flowengine.workflow.domain.model.opinion.Opinion> opinionList);

    // ========== ProcOpinion PO/VO ==========
    @Mappings({
        @Mapping(target = "opinionId", ignore = true),
        @Mapping(target = "content", ignore = true),
        @Mapping(target = "opinionType", ignore = true),
        @Mapping(target = "loginName", ignore = true),
        @Mapping(target = "department", ignore = true),
        @Mapping(target = "startTime", ignore = true),
        @Mapping(target = "postTime", ignore = true),
        @Mapping(target = "progress", ignore = true),
        @Mapping(target = "efficiency", ignore = true),
        @Mapping(target = "delFlag", ignore = true),
        @Mapping(target = "score", ignore = true)
    })
    ProcOpinionVO toProcOpinionVO(ProcOpinionPO po);
    List<ProcOpinionVO> toProcOpinionVOList(List<ProcOpinionPO> poList);

    /**
     * 领域意见（已按协同工作配置过滤/脱敏）转旧流程任务 VO。
     * opinionType 在领域模型里是 Integer，需走字符串代码转换而不是直接 String.valueOf。
     */
    @Mappings({
        @Mapping(target = "opinionType", source = "opinionTypeStr"),
        @Mapping(target = "postTime", source = "createTime")
    })
    ProcOpinionVO toProcOpinionVO(org.flowengine.workflow.domain.model.opinion.Opinion opinion);
    List<ProcOpinionVO> toProcOpinionVOListFromDomain(List<org.flowengine.workflow.domain.model.opinion.Opinion> opinionList);

    // ========== RelatedData PO/VO ==========
    @Mappings({
        @Mapping(target = "dataId", ignore = true),
        @Mapping(target = "updateTime", ignore = true),
        @Mapping(target = "delFlag", ignore = true)
    })
    RelatedDataVO toRelatedDataVO(WorkflowRelatedDataPO po);
    List<RelatedDataVO> toRelatedDataVOList(List<WorkflowRelatedDataPO> poList);

    /**
     * 2 第 6 批新增：接收领域模型 WorkflowRelatedData（WorkflowRelatedDataRepository 端口出参）。
     * 字段映射与上方 toRelatedDataVO(WorkflowRelatedDataPO) 逐字对齐。
     */
    @Mappings({
        @Mapping(target = "dataId", ignore = true),
        @Mapping(target = "updateTime", ignore = true),
        @Mapping(target = "delFlag", ignore = true)
    })
    RelatedDataVO toRelatedDataVOFromDomain(
            org.flowengine.workflow.domain.model.instance.WorkflowRelatedData data);
    List<RelatedDataVO> toRelatedDataVOListFromDomain(
            List<org.flowengine.workflow.domain.model.instance.WorkflowRelatedData> dataList);

    // ========== InstRelatedData PO/VO (兼容oa-jees…系统) ==========
    @Mappings({
        @Mapping(target = "id", ignore = true),
        @Mapping(target = "dataId", ignore = true),
        @Mapping(target = "dataType", ignore = true),
        @Mapping(target = "dataKey", ignore = true),
        @Mapping(target = "dataValue", source = "dataContent"),
        @Mapping(target = "createUser", ignore = true),
        @Mapping(target = "updateTime", ignore = true),
        @Mapping(target = "delFlag", ignore = true)
    })
    RelatedDataVO toRelatedDataVOFromInst(InstRelatedDataPO po);
    List<RelatedDataVO> toRelatedDataVOListFromInst(List<InstRelatedDataPO> poList);

    /**
     * 2 第 6 批新增：接收领域模型 InstRelatedData（InstRelatedDataRepository 端口出参）。
     * 字段映射与上方 toRelatedDataVOFromInst(InstRelatedDataPO) 逐字对齐（dataValue 取 dataContent）。
     */
    @Mappings({
        @Mapping(target = "id", ignore = true),
        @Mapping(target = "dataId", ignore = true),
        @Mapping(target = "dataType", ignore = true),
        @Mapping(target = "dataKey", ignore = true),
        @Mapping(target = "dataValue", source = "dataContent"),
        @Mapping(target = "createUser", ignore = true),
        @Mapping(target = "updateTime", ignore = true),
        @Mapping(target = "delFlag", ignore = true)
    })
    RelatedDataVO toRelatedDataVOFromInstDomain(
            org.flowengine.workflow.domain.model.instance.InstRelatedData data);
    List<RelatedDataVO> toRelatedDataVOListFromInstDomain(
            List<org.flowengine.workflow.domain.model.instance.InstRelatedData> dataList);

    // ========== Stamp PO/VO ==========
    @Mappings({
        @Mapping(target = "isDefault", expression = "java(booleanToInteger(po.getIsDefault()))"),
        @Mapping(target = "userName", ignore = true),
        @Mapping(target = "status", ignore = true)
    })
    StampVO toStampVO(WorkflowStampPO po);
    List<StampVO> toStampVOList(List<WorkflowStampPO> poList);

    /**
     * 2 第 6 批 DDD 分层整改：接收领域模型 WorkflowStamp（WorkflowStampRepository 端口出参）。
     * 字段映射与上方 toStampVO(WorkflowStampPO) 逐字对齐（isDefault 走 booleanToInteger）。
     */
    default StampVO toStampVOFromDomain(
            org.flowengine.workflow.domain.model.workflow.WorkflowStamp po) {
        if (po == null) {
            return null;
        }
        StampVO vo = new StampVO();
        vo.setId(po.getId());
        vo.setUserId(po.getUserId());
        vo.setStampName(po.getStampName());
        vo.setStampPath(po.getStampPath());
        vo.setStampType(po.getStampType());
        vo.setIsDefault(booleanToInteger(po.getIsDefault()));
        vo.setWidth(po.getWidth());
        vo.setHeight(po.getHeight());
        vo.setCreateTime(po.getCreateTime());
        vo.setUpdateTime(po.getUpdateTime());
        vo.setDelFlag(po.getDelFlag());
        return vo;
    }

    default List<StampVO> toStampVOListFromDomain(
            List<org.flowengine.workflow.domain.model.workflow.WorkflowStamp> poList) {
        if (poList == null) {
            return java.util.Collections.emptyList();
        }
        return poList.stream()
                .map(this::toStampVOFromDomain)
                .collect(java.util.stream.Collectors.toList());
    }

    // ========== Subscribe PO/VO ==========
    @Mappings({
        @Mapping(target = "subscribeUserId", source = "userId"),
        @Mapping(target = "subscribeUserName", source = "userName")
    })
    SubscribeVO toSubscribeVO(WfSubscribePO po);
    List<SubscribeVO> toSubscribeVOList(List<WfSubscribePO> poList);

    // ========== Favorite PO/VO ==========
    @Mappings({
        @Mapping(target = "favoriteUserId", source = "userId"),
        @Mapping(target = "favoriteUserName", source = "userName"),
        @Mapping(target = "sortOrder", ignore = true),
        @Mapping(target = "updateTime", source = "removeTime")
    })
    FavoriteVO toFavoriteVO(WfFavoritePO po);
    List<FavoriteVO> toFavoriteVOList(List<WfFavoritePO> poList);

    // ========== UrgeRecord PO/VO ==========
    @Mappings({
        @Mapping(target = "urgeId", ignore = true),
        @Mapping(target = "message", ignore = true),
        @Mapping(target = "updateTime", ignore = true)
    })
    UrgeRecordVO toUrgeRecordVO(WfUrgeRecordPO po);
    List<UrgeRecordVO> toUrgeRecordVOList(List<WfUrgeRecordPO> poList);

    /**
     * 20261212：AD-002 第七批。催办记录 领域模型 → VO，
     * 字段集与上方 MapStruct 生成的 {@code toUrgeRecordVO(WfUrgeRecordPO)}
     * 逐字一一对应（12 个 setter；urgeId/message/updateTime 在 PO 映射里被
     * {@code @Mapping(ignore=true)}，此处同样保持 null；urgeType 走同一个
     * {@link #stringStatusToInteger}，非数字码（SINGLE/ALL）两侧都收敛为 null；
     * recordId/stepId/stepName/taskId/urgeRemark/resultCode/resultMsg/notifyId/tenantId
     * 不在 VO 字段集内，不映射）。null 入参返回 null，与 MapStruct 列表映射口径一致。
     */
    default UrgeRecordVO toUrgeRecordVOFromDomain(
            org.flowengine.workflow.domain.model.instance.WfUrgeRecord domain) {
        if (domain == null) {
            return null;
        }
        UrgeRecordVO vo = new UrgeRecordVO();
        vo.setId(domain.getId());
        vo.setInstId(domain.getInstId());
        vo.setProcId(domain.getProcId());
        vo.setProcKey(domain.getProcKey());
        vo.setUrgeUserId(domain.getUrgeUserId());
        vo.setUrgeUserName(domain.getUrgeUserName());
        vo.setTargetUserId(domain.getTargetUserId());
        vo.setTargetUserName(domain.getTargetUserName());
        vo.setUrgeType(stringStatusToInteger(domain.getUrgeType()));
        vo.setUrgeTime(domain.getUrgeTime());
        vo.setCreateTime(domain.getCreateTime());
        vo.setDelFlag(domain.getDelFlag());
        return vo;
    }

    default List<UrgeRecordVO> toUrgeRecordVOListFromDomain(
            List<org.flowengine.workflow.domain.model.instance.WfUrgeRecord> domainList) {
        if (domainList == null) {
            return null;
        }
        return domainList.stream()
                .map(this::toUrgeRecordVOFromDomain)
                .collect(java.util.stream.Collectors.toList());
    }

    // ========== UrgencyChangeLog PO/VO ==========
    @Mappings({
        @Mapping(target = "updateTime", ignore = true)
    })
    UrgencyChangeLogVO toUrgencyChangeLogVO(WfUrgencyChangeLogPO po);
    List<UrgencyChangeLogVO> toUrgencyChangeLogVOList(List<WfUrgencyChangeLogPO> poList);

    /**
     * 20261212-chenweihua：AD-002 第三批。紧急程度变更日志 领域模型 → VO，
     * 字段集与上方 MapStruct 生成的 {@code toUrgencyChangeLogVO(WfUrgencyChangeLogPO)}
     * 逐字一一对应（updateTime 在 PO 映射里被 {@code @Mapping(ignore=true)}，此处同样保持 null；
     * tenantId 不在 VO 字段集内，不映射）。null 入参返回 null，与 MapStruct 列表映射口径一致。
     */
    default UrgencyChangeLogVO toUrgencyChangeLogVOFromDomain(
            org.flowengine.workflow.domain.model.instance.WfUrgencyChangeLog domain) {
        if (domain == null) {
            return null;
        }
        UrgencyChangeLogVO vo = new UrgencyChangeLogVO();
        vo.setId(domain.getId());
        vo.setLogId(domain.getLogId());
        vo.setInstId(domain.getInstId());
        vo.setProcId(domain.getProcId());
        vo.setProcKey(domain.getProcKey());
        vo.setOldUrgency(domain.getOldUrgency());
        vo.setOldUrgencyName(domain.getOldUrgencyName());
        vo.setNewUrgency(domain.getNewUrgency());
        vo.setNewUrgencyName(domain.getNewUrgencyName());
        vo.setChangeUserId(domain.getChangeUserId());
        vo.setChangeUserName(domain.getChangeUserName());
        vo.setChangeReason(domain.getChangeReason());
        vo.setChangeTime(domain.getChangeTime());
        vo.setCreateTime(domain.getCreateTime());
        vo.setDelFlag(domain.getDelFlag());
        return vo;
    }

    default List<UrgencyChangeLogVO> toUrgencyChangeLogVOListFromDomain(
            List<org.flowengine.workflow.domain.model.instance.WfUrgencyChangeLog> domainList) {
        if (domainList == null) {
            return null;
        }
        return domainList.stream()
                .map(this::toUrgencyChangeLogVOFromDomain)
                .collect(java.util.stream.Collectors.toList());
    }

    // ========== ProcTask PO/VO ==========
    @Mappings({
        @Mapping(target = "instId", ignore = true),
        @Mapping(target = "procId", ignore = true),
        @Mapping(target = "procKey", ignore = true),
        @Mapping(target = "stepId", ignore = true),
        @Mapping(target = "stepName", ignore = true),
        @Mapping(target = "assigneeName", ignore = true),
        @Mapping(target = "startTime", ignore = true),
        @Mapping(target = "taskStatus", ignore = true),
        @Mapping(target = "delegationStatus", ignore = true),
        @Mapping(target = "description", ignore = true)
    })
    ProcTaskVO toProcTaskVO(ProcTaskPO po);
    List<ProcTaskVO> toProcTaskVOList(List<ProcTaskPO> poList);

    /**
     * AD-002 第十批：领域模型 ProcTask（ProcTaskRepository 端口出参）转 VO。
     * 字段映射与上方 toProcTaskVO(ProcTaskPO) 逐字对齐（10 个 ignore 保持，
     * priority String→Integer 转换口径不变）。
     */
    @Mappings({
        @Mapping(target = "instId", ignore = true),
        @Mapping(target = "procId", ignore = true),
        @Mapping(target = "procKey", ignore = true),
        @Mapping(target = "stepId", ignore = true),
        @Mapping(target = "stepName", ignore = true),
        @Mapping(target = "assigneeName", ignore = true),
        @Mapping(target = "startTime", ignore = true),
        @Mapping(target = "taskStatus", ignore = true),
        @Mapping(target = "delegationStatus", ignore = true),
        @Mapping(target = "description", ignore = true)
    })
    ProcTaskVO toProcTaskVOFromDomain(org.flowengine.workflow.domain.model.task.ProcTask task);
    List<ProcTaskVO> toProcTaskVOListFromDomain(List<org.flowengine.workflow.domain.model.task.ProcTask> taskList);

    // ========== ProcSetting PO/VO ==========
    @Mappings({
        @Mapping(target = "description", ignore = true),
        // 【修复20260724】createBy 字段为 SaToken 风格字符串（如 "sys_user:1"），
        // 直接 Long.parseLong 抛 NumberFormatException；用 expression 走 default 方法解析。
        // 注：ProcSettingVO 没有 updateBy 字段，故不需要 ignore。
        @Mapping(target = "createBy", expression = "java(parseSaTokenUserId(po.getCreateBy()))")
    })
    ProcSettingVO toProcSettingVO(ProcSettingPO po);
    List<ProcSettingVO> toProcSettingVOList(List<ProcSettingPO> poList);

    // ========== ProcSetting 领域模型/VO 转换 ==========
    // 第6批 DDD 分层整改：将 ProcSettingPO 替换为 ProcSetting 领域模型，
    // 字段映射与上方 toProcSettingVO(ProcSettingPO) 逐字对齐（description 无来源保持 null，
    // createBy 走 parseSaTokenUserId 解析 SaToken 风格字符串）。
    default ProcSettingVO toProcSettingVOFromDomain(org.flowengine.workflow.domain.model.definition.ProcSetting po) {
        if (po == null) {
            return null;
        }
        ProcSettingVO vo = new ProcSettingVO();
        vo.setId(po.getId());
        vo.setProcDefKey(po.getProcDefKey());
        vo.setProcDefName(po.getProcDefName());
        vo.setSettingType(po.getSettingType());
        vo.setSettingKey(po.getSettingKey());
        vo.setSettingValue(po.getSettingValue());
        vo.setStatus(po.getStatus());
        vo.setCreateBy(parseSaTokenUserId(po.getCreateBy()));
        vo.setCreateTime(po.getCreateTime());
        vo.setUpdateTime(po.getUpdateTime());
        vo.setDelFlag(po.getDelFlag());
        return vo;
    }

    default List<ProcSettingVO> toProcSettingVOListFromDomain(
            List<org.flowengine.workflow.domain.model.definition.ProcSetting> poList) {
        if (poList == null) {
            return java.util.Collections.emptyList();
        }
        return poList.stream()
                .map(this::toProcSettingVOFromDomain)
                .collect(java.util.stream.Collectors.toList());
    }

    // ========== ProcDef PO/VO ==========
    @Mappings({
        @Mapping(target = "procDefId", ignore = true),
        @Mapping(target = "category", ignore = true),
        @Mapping(target = "diagramResource", ignore = true),
        @Mapping(target = "xmlResource", ignore = true),
        @Mapping(target = "deploymentId", ignore = true),
        @Mapping(target = "deploymentTime", ignore = true),
        @Mapping(target = "isLatest", ignore = true),
        @Mapping(target = "isSuspended", ignore = true)
    })
    ProcDefVO toProcDefVO(ProcDefPO po);
    List<ProcDefVO> toProcDefVOList(List<ProcDefPO> poList);

    /**
     * 2 第 6 批 DDD 分层整改：接收领域模型 ProcDef（ProcDefRepository 端口出参）。
     * 字段映射与上方 toProcDefVO(ProcDefPO) 逐字对齐
     * （procDefId/category/diagramResource/xmlResource/deploymentId/deploymentTime/isLatest/isSuspended 无来源保持 null）。
     */
    default ProcDefVO toProcDefVOFromDomain(org.flowengine.workflow.domain.model.definition.ProcDef po) {
        if (po == null) {
            return null;
        }
        ProcDefVO vo = new ProcDefVO();
        vo.setId(po.getId());
        vo.setProcDefKey(po.getProcDefKey());
        vo.setProcDefName(po.getProcDefName());
        vo.setVersion(po.getVersion());
        vo.setDescription(po.getDescription());
        vo.setStatus(po.getStatus());
        vo.setCreateTime(po.getCreateTime());
        vo.setUpdateTime(po.getUpdateTime());
        vo.setDelFlag(po.getDelFlag());
        return vo;
    }

    default List<ProcDefVO> toProcDefVOListFromDomain(
            List<org.flowengine.workflow.domain.model.definition.ProcDef> poList) {
        if (poList == null) {
            return java.util.Collections.emptyList();
        }
        return poList.stream()
                .map(this::toProcDefVOFromDomain)
                .collect(java.util.stream.Collectors.toList());
    }

    // ========== MonitorStat 领域模型/VO 转换 ==========
    // 第 6 批 DDD 分层整改：接收领域模型 MonitorStat（MonitorStatRepository 端口出参）。
    // 字段映射与上方 toMonitorStatVO(MonitorStatPO) 逐字对齐。
    default MonitorStatVO toMonitorStatVOFromDomain(org.flowengine.workflow.domain.model.definition.MonitorStat po) {
        if (po == null) {
            return null;
        }
        MonitorStatVO vo = new MonitorStatVO();
        vo.setId(po.getId());
        vo.setStatDate(po.getStatDate());
        vo.setProcDefKey(po.getProcDefKey());
        vo.setProcDefName(po.getProcDefName());
        vo.setStartCount(po.getStartCount());
        vo.setCompleteCount(po.getCompleteCount());
        vo.setRunningCount(po.getRunningCount());
        vo.setRejectCount(po.getRejectCount());
        vo.setCancelCount(po.getCancelCount());
        vo.setAvgDuration(po.getAvgDuration());
        vo.setTotalDuration(po.getTotalDuration());
        vo.setHandleCount(po.getHandleCount());
        vo.setTenantId(po.getTenantId());
        vo.setCreateTime(po.getCreateTime());
        vo.setUpdateTime(po.getUpdateTime());
        return vo;
    }

    default List<MonitorStatVO> toMonitorStatVOListFromDomain(
            List<org.flowengine.workflow.domain.model.definition.MonitorStat> poList) {
        if (poList == null) {
            return java.util.Collections.emptyList();
        }
        return poList.stream()
                .map(this::toMonitorStatVOFromDomain)
                .collect(java.util.stream.Collectors.toList());
    }

    // ========== InstTimingSubmit 领域模型/VO 转换 ==========
    // 第 6 批 DDD 分层整改：接收领域模型 InstTimingSubmit（InstTimingSubmitRepository 端口出参）。
    // 字段映射与上方 toInstTimingSubmitVO(InstTimingSubmitPO) 逐字对齐
    // （procKey/stepName/targetUserId/targetUserName/submitType 无来源保持 null，reason 取 remark）。
    default InstTimingSubmitVO toInstTimingSubmitVOFromDomain(
            org.flowengine.workflow.domain.model.instance.InstTimingSubmit po) {
        if (po == null) {
            return null;
        }
        InstTimingSubmitVO vo = new InstTimingSubmitVO();
        vo.setId(po.getId());
        vo.setInstId(po.getInstId());
        vo.setProcId(po.getProcId());
        vo.setStepId(po.getStepId());
        vo.setSubmitTime(po.getSubmitTime());
        vo.setStatus(po.getStatus());
        vo.setReason(po.getRemark());
        vo.setCreateTime(po.getCreateTime());
        vo.setUpdateTime(po.getUpdateTime());
        vo.setDelFlag(po.getDelFlag());
        return vo;
    }

    default List<InstTimingSubmitVO> toInstTimingSubmitVOListFromDomain(
            List<org.flowengine.workflow.domain.model.instance.InstTimingSubmit> poList) {
        if (poList == null) {
            return java.util.Collections.emptyList();
        }
        return poList.stream()
                .map(this::toInstTimingSubmitVOFromDomain)
                .collect(java.util.stream.Collectors.toList());
    }

    // ========== InstBack PO/VO ==========
    @Mappings({
        @Mapping(target = "backId", ignore = true),
        @Mapping(target = "procId", ignore = true),
        @Mapping(target = "stepId", ignore = true),
        @Mapping(target = "backUserId", ignore = true),
        @Mapping(target = "backUserName", ignore = true),
        @Mapping(target = "createTime", ignore = true),
        @Mapping(target = "delFlag", ignore = true)
    })
    InstBackVO toInstBackVO(InstBackPO po);
    List<InstBackVO> toInstBackVOList(List<InstBackPO> poList);

    // ========== InstCC PO/VO ==========
    @Mappings({
        @Mapping(target = "ccId", ignore = true),
        @Mapping(target = "procId", ignore = true),
        @Mapping(target = "ccUserName", ignore = true),
        @Mapping(target = "isRead", ignore = true)
    })
    InstCCVO toInstCCVO(InstCCPO po);
    List<InstCCVO> toInstCCVOList(List<InstCCPO> poList);

    /**
     * AD-002 第十五批：领域模型 InstBack（InstBackRepository 端口出参）转 VO。
     * 字段映射与上方 {@code toInstBackVO(InstBackPO)} 生成结果逐字对齐
     * （7 个 ignore 目标保持 null：backId/procId/stepId/backUserId/backUserName/createTime/delFlag；
     * PO 独有 fromStepName/toStepName/toTaskId/backType/fromUserName/toUserName 不在 VO 字段集内）。
     * null 入参返回 null，与 MapStruct 列表映射口径一致。
     */
    default InstBackVO toInstBackVOFromDomain(
            org.flowengine.workflow.domain.model.instance.InstBack domain) {
        if (domain == null) {
            return null;
        }
        InstBackVO vo = new InstBackVO();
        vo.setId(domain.getId());
        vo.setInstId(domain.getInstId());
        vo.setFromStepId(domain.getFromStepId());
        vo.setToStepId(domain.getToStepId());
        vo.setOpinion(domain.getOpinion());
        vo.setBackTime(domain.getBackTime());
        return vo;
    }

    default List<InstBackVO> toInstBackVOListFromDomain(
            List<org.flowengine.workflow.domain.model.instance.InstBack> domainList) {
        if (domainList == null) {
            return null;
        }
        return domainList.stream()
                .map(this::toInstBackVOFromDomain)
                .collect(java.util.stream.Collectors.toList());
    }

    /**
     * AD-002 第十五批：领域模型 InstCc（InstCcRepository 端口出参）转 VO。
     * 字段映射与上方 {@code toInstCCVO(InstCCPO)} 生成结果逐字对齐
     * （4 个 ignore 目标保持 null：ccId/procId/ccUserName/isRead；
     * PO 独有 stepName/taskId/ccFormUserId/ccToUserId/operator/readStatus 不在 VO 字段集内）。
     * null 入参返回 null，与 MapStruct 列表映射口径一致。
     */
    default InstCCVO toInstCCVOFromDomain(
            org.flowengine.workflow.domain.model.instance.InstCc domain) {
        if (domain == null) {
            return null;
        }
        InstCCVO vo = new InstCCVO();
        vo.setId(domain.getId());
        vo.setInstId(domain.getInstId());
        vo.setStepId(domain.getStepId());
        vo.setCcUserId(domain.getCcUserId());
        vo.setOpinion(domain.getOpinion());
        vo.setReadTime(domain.getReadTime());
        vo.setCcTime(domain.getCcTime());
        vo.setCreateTime(domain.getCreateTime());
        vo.setDelFlag(domain.getDelFlag());
        return vo;
    }

    default List<InstCCVO> toInstCCVOListFromDomain(
            List<org.flowengine.workflow.domain.model.instance.InstCc> domainList) {
        if (domainList == null) {
            return null;
        }
        return domainList.stream()
                .map(this::toInstCCVOFromDomain)
                .collect(java.util.stream.Collectors.toList());
    }

    // ========== InstUrge PO/VO ==========
    @Mappings({
        @Mapping(target = "urgeId", ignore = true),
        @Mapping(target = "procId", ignore = true),
        @Mapping(target = "urgeUserId", ignore = true),
        @Mapping(target = "urgeUserName", ignore = true),
        @Mapping(target = "targetUserId", ignore = true),
        @Mapping(target = "targetUserName", ignore = true)
    })
    InstUrgeVO toInstUrgeVO(InstUrgePO po);
    List<InstUrgeVO> toInstUrgeVOList(List<InstUrgePO> poList);

    /**
     * AD-002 第十批：领域模型 InstUrge（InstUrgeRepository 端口出参）转 VO。
     * 字段映射与上方 toInstUrgeVO(InstUrgePO) 逐字对齐（6 个 ignore 保持）。
     */
    @Mappings({
        @Mapping(target = "urgeId", ignore = true),
        @Mapping(target = "procId", ignore = true),
        @Mapping(target = "urgeUserId", ignore = true),
        @Mapping(target = "urgeUserName", ignore = true),
        @Mapping(target = "targetUserId", ignore = true),
        @Mapping(target = "targetUserName", ignore = true)
    })
    InstUrgeVO toInstUrgeVOFromDomain(org.flowengine.workflow.domain.model.instance.InstUrge urge);
    List<InstUrgeVO> toInstUrgeVOListFromDomain(List<org.flowengine.workflow.domain.model.instance.InstUrge> urgeList);

    // ========== Category 领域模型/VO 转换 ==========
    // 开发时间：2026-09-04 DDD 分层整改：将 CategoryPO 替换为 Category 领域模型
    @Mappings({
        @Mapping(target = "children", ignore = true)
    })
    CategoryVO toCategoryVO(org.flowengine.workflow.domain.model.definition.Category po);
    List<CategoryVO> toCategoryVOList(List<org.flowengine.workflow.domain.model.definition.Category> poList);
    @Mappings({
        @Mapping(target = "categoryId", ignore = true)
    })
    org.flowengine.workflow.domain.model.definition.Category toCategory(CategoryVO vo);
    List<org.flowengine.workflow.domain.model.definition.Category> toCategoryList(List<CategoryVO> voList);

    // ========== Comment PO/VO ==========
    @Mappings({
        @Mapping(target = "userId", ignore = true)
    })
    CommentVO toCommentVO(CommentPO po);
    List<CommentVO> toCommentVOList(List<CommentPO> poList);

    // ========== WorkflowBadge PO/VO ==========
    @Mappings({
        @Mapping(target = "userName", ignore = true),
        @Mapping(target = "procKey", ignore = true),
        @Mapping(target = "procName", ignore = true),
        @Mapping(target = "totalBadge", ignore = true),
        @Mapping(target = "delFlag", ignore = true)
    })
    WorkflowBadgeVO toWorkflowBadgeVO(WorkflowBadgePO po);
    List<WorkflowBadgeVO> toWorkflowBadgeVOList(List<WorkflowBadgePO> poList);

    /**
     * 2 第 6 批 DDD 分层整改：接收领域模型 WorkflowBadge（WorkflowBadgeRepository 端口出参）。
     * 字段映射与上方 toWorkflowBadgeVO(WorkflowBadgePO) 逐字对齐
     * （userName/procKey/procName/totalBadge/delFlag 无来源保持 null）。
     */
    default WorkflowBadgeVO toWorkflowBadgeVOFromDomain(
            org.flowengine.workflow.domain.model.workflow.WorkflowBadge po) {
        if (po == null) {
            return null;
        }
        WorkflowBadgeVO vo = new WorkflowBadgeVO();
        vo.setId(po.getId());
        vo.setUserId(po.getUserId());
        vo.setProcId(po.getProcId());
        vo.setTodoCount(po.getTodoCount());
        vo.setDoneCount(po.getDoneCount());
        vo.setCcCount(po.getCcCount());
        vo.setUpdateTime(po.getUpdateTime());
        return vo;
    }

    default List<WorkflowBadgeVO> toWorkflowBadgeVOListFromDomain(
            List<org.flowengine.workflow.domain.model.workflow.WorkflowBadge> poList) {
        if (poList == null) {
            return java.util.Collections.emptyList();
        }
        return poList.stream()
                .map(this::toWorkflowBadgeVOFromDomain)
                .collect(java.util.stream.Collectors.toList());
    }

    // ========== ProcessDefinition (ProcInfo) PO/VO ==========
    @Mappings({
        @Mapping(target = "procName", ignore = true),
        @Mapping(target = "category", ignore = true),
        @Mapping(target = "formId", ignore = true),
        @Mapping(target = "formName", ignore = true),
        @Mapping(target = "tableName", ignore = true),
        @Mapping(target = "createTime", ignore = true),
        @Mapping(target = "updateTime", ignore = true)
    })
    ProcessDefinitionVO toProcessDefinitionVO(ProcInfoPO po);
    List<ProcessDefinitionVO> toProcessDefinitionVOList(List<ProcInfoPO> poList);

    // ========== ProcessDefinition (ProcInfo) PO/DTO ==========
    @Mappings({
        @Mapping(target = "instanceCount", ignore = true),
        @Mapping(target = "categoryName", ignore = true),
        @Mapping(target = "key", ignore = true),
        @Mapping(target = "category", ignore = true),
        @Mapping(target = "deptId", ignore = true),
        @Mapping(target = "deptName", ignore = true),
        @Mapping(target = "deploymentId", ignore = true),
        @Mapping(target = "suspended", ignore = true),
        @Mapping(target = "resourceName", ignore = true),
        @Mapping(target = "diagramResourceName", ignore = true),
        @Mapping(target = "createTime", ignore = true),
        @Mapping(target = "isDeleted", ignore = true),
        @Mapping(target = "collection", ignore = true),
        @Mapping(target = "source", ignore = true),
        // ProcInfoPO（fe_wf_proc_info）没有这三列，
        // 它们属于 fe_wf_model，由 ProcessDefinitionApplicationService 的 buildDrafts /
        // buildPublished 从 WorkflowModelPO 透传，MapStruct 这里无从取值。
        @Mapping(target = "createBy", ignore = true),
        @Mapping(target = "creatorName", ignore = true),
        @Mapping(target = "externalUse", ignore = true)
    })
    ProcessDefinitionDTO toProcessDefinitionDTO(ProcInfoPO po);
    List<ProcessDefinitionDTO> toProcessDefinitionDTOList(List<ProcInfoPO> poList);

    // ========== ProcessDefinition (ProcInfo) 领域模型/DTO（AD-002 第五批端口化） ==========
    // ignore 清单与上方 ProcInfoPO 版本逐字一致；domain ProcInfo 与 PO 的
    // id/name/version/description/status 字段同名同型，MapStruct 生成映射等价
    // （id Long→String、status Integer→String 均走同一 null 安全转换）。
    @Mappings({
        @Mapping(target = "instanceCount", ignore = true),
        @Mapping(target = "categoryName", ignore = true),
        @Mapping(target = "key", ignore = true),
        @Mapping(target = "category", ignore = true),
        @Mapping(target = "deptId", ignore = true),
        @Mapping(target = "deptName", ignore = true),
        @Mapping(target = "deploymentId", ignore = true),
        @Mapping(target = "suspended", ignore = true),
        @Mapping(target = "resourceName", ignore = true),
        @Mapping(target = "diagramResourceName", ignore = true),
        @Mapping(target = "createTime", ignore = true),
        @Mapping(target = "isDeleted", ignore = true),
        @Mapping(target = "collection", ignore = true),
        @Mapping(target = "source", ignore = true),
        // ProcInfo（fe_wf_proc_info）没有这三列，
        // 它们属于 fe_wf_model，由 ProcessDefinitionApplicationService 的 buildDrafts /
        // buildPublished 从 WorkflowModel 透传，MapStruct 这里无从取值。
        @Mapping(target = "createBy", ignore = true),
        @Mapping(target = "creatorName", ignore = true),
        @Mapping(target = "externalUse", ignore = true)
    })
    ProcessDefinitionDTO toProcessDefinitionDTOFromDomain(
            org.flowengine.workflow.domain.model.definition.ProcInfo domain);

    /** null 入参返回 null、逐元素映射，与 MapStruct 列表映射口径一致。 */
    default List<ProcessDefinitionDTO> toProcessDefinitionDTOListFromDomain(
            List<org.flowengine.workflow.domain.model.definition.ProcInfo> domainList) {
        if (domainList == null) {
            return null;
        }
        return domainList.stream()
                .map(this::toProcessDefinitionDTOFromDomain)
                .collect(java.util.stream.Collectors.toList());
    }

    // ========== WorkflowModel PO/VO ==========
    @Mappings({
        @Mapping(target = "modelId", ignore = true),
        @Mapping(target = "name", source = "modelName"),
        @Mapping(target = "category", source = "categoryId"),
        @Mapping(target = "modelType", ignore = true),
        @Mapping(target = "modelContent", ignore = true),
        @Mapping(target = "diagramData", ignore = true),
        @Mapping(target = "deptName", ignore = true),
        @Mapping(target = "catename", ignore = true),
        @Mapping(target = "creatorName", ignore = true),
        @Mapping(target = "creatime", ignore = true),
        // 【修复20250622】将 id 转为字符串，避免 JavaScript 精度丢失
        @Mapping(target = "id", expression = "java(String.valueOf(po.getId()))"),
        // 【修复20260724】createBy 字段为 SaToken 风格字符串（如 "sys_user:1"），
        // 直接 Long.parseLong 抛 NumberFormatException；用 expression 走 default 方法解析。
        // 注：WorkflowModelVO 没有 updateBy 字段，故不需要 ignore。
        @Mapping(target = "createBy", expression = "java(parseSaTokenUserId(po.getCreateBy()))")
    })
    WorkflowModelVO toWorkflowModelVO(WorkflowModelPO po);
    List<WorkflowModelVO> toWorkflowModelVOList(List<WorkflowModelPO> poList);

    // ========== WorkflowModel 领域模型/VO（AD-002 第八批端口化） ==========
    // ignore/显式映射清单与上方 WorkflowModelPO 版本逐字一致；domain WorkflowModel 与 PO
    // 字段同名同型（52 字段平移），MapStruct 生成映射等价。
    // id 表达式保持 String.valueOf（null id 两侧同样得到 "null" 字面量，不得"顺手"改 null 安全）。
    @Mappings({
        @Mapping(target = "modelId", ignore = true),
        @Mapping(target = "name", source = "modelName"),
        @Mapping(target = "category", source = "categoryId"),
        @Mapping(target = "modelType", ignore = true),
        @Mapping(target = "modelContent", ignore = true),
        @Mapping(target = "diagramData", ignore = true),
        @Mapping(target = "deptName", ignore = true),
        @Mapping(target = "catename", ignore = true),
        @Mapping(target = "creatorName", ignore = true),
        @Mapping(target = "creatime", ignore = true),
        @Mapping(target = "id", expression = "java(String.valueOf(model.getId()))"),
        @Mapping(target = "createBy", expression = "java(parseSaTokenUserId(model.getCreateBy()))")
    })
    WorkflowModelVO toWorkflowModelVOFromDomain(
            org.flowengine.workflow.domain.model.definition.WorkflowModel model);

    /** null 入参返回 null、逐元素映射，与 MapStruct 列表映射口径一致。 */
    default List<WorkflowModelVO> toWorkflowModelVOListFromDomain(
            List<org.flowengine.workflow.domain.model.definition.WorkflowModel> modelList) {
        if (modelList == null) {
            return null;
        }
        return modelList.stream()
                .map(this::toWorkflowModelVOFromDomain)
                .collect(java.util.stream.Collectors.toList());
    }

    // ========== ExternalConfig PO/VO ==========
    @Mappings({
        @Mapping(target = "id", ignore = true),
        @Mapping(target = "secretKey", ignore = true),
        @Mapping(target = "status", ignore = true),
        @Mapping(target = "description", ignore = true),
        @Mapping(target = "delFlag", ignore = true)
    })
    ExternalConfigVO toExternalConfigVO(ExternalConfigPO po);
    List<ExternalConfigVO> toExternalConfigVOList(List<ExternalConfigPO> poList);

    /**
     * 20261212：AD-002 第九批。外部系统配置 领域模型 → VO，
     * 字段集与上方 MapStruct 生成的 {@code toExternalConfigVO(ExternalConfigPO)}
     * 逐字一一对应（6 个同名直传 setter；id/secretKey/status/description/delFlag
     * 在 PO 映射里被 {@code @Mapping(ignore=true)}，此处同样保持 null）。
     * null 入参返回 null，与 MapStruct 映射口径一致。
     */
    default ExternalConfigVO toExternalConfigVOFromDomain(
            org.flowengine.workflow.domain.model.config.ExternalConfig config) {
        if (config == null) {
            return null;
        }
        ExternalConfigVO vo = new ExternalConfigVO();
        vo.setConfigId(config.getConfigId());
        vo.setExternalSystem(config.getExternalSystem());
        vo.setApiKey(config.getApiKey());
        vo.setCallbackUrl(config.getCallbackUrl());
        vo.setCreateTime(config.getCreateTime());
        vo.setUpdateTime(config.getUpdateTime());
        return vo;
    }

    // ========== FlowLedgerColumn PO/VO ==========
    @Mappings({
        @Mapping(target = "visible", ignore = true),
        @Mapping(target = "sortOrder", ignore = true),
        @Mapping(target = "createTime", ignore = true),
        @Mapping(target = "updateTime", ignore = true)
    })
    FlowLedgerColumnVO toFlowLedgerColumnVO(FlowLedgerColumnPO po);
    List<FlowLedgerColumnVO> toFlowLedgerColumnVOList(List<FlowLedgerColumnPO> poList);

    // ========== InstinfoUeditor PO/VO ==========
    @Mappings({
        @Mapping(target = "editorId", ignore = true),
        @Mapping(target = "stepId", ignore = true),
        @Mapping(target = "userId", ignore = true),
        @Mapping(target = "userName", ignore = true)
    })
    InstinfoUeditorVO toInstinfoUeditorVO(InstinfoUeditorPO po);
    List<InstinfoUeditorVO> toInstinfoUeditorVOList(List<InstinfoUeditorPO> poList);

    // ========== InstinfoUeditorStamp PO/VO ==========
    @Mappings({
        @Mapping(target = "stampId", ignore = true),
        @Mapping(target = "editorId", ignore = true),
        @Mapping(target = "stampName", ignore = true),
        @Mapping(target = "stampPath", ignore = true),
        @Mapping(target = "userId", ignore = true),
        @Mapping(target = "userName", ignore = true),
        @Mapping(target = "stampTime", ignore = true)
    })
    InstinfoUeditorStampVO toInstinfoUeditorStampVO(InstinfoUeditorStampPO po);
    List<InstinfoUeditorStampVO> toInstinfoUeditorStampVOList(List<InstinfoUeditorStampPO> poList);

    // ========== InstinfoUeditorLog PO/VO ==========
    @Mappings({
        @Mapping(target = "logId", ignore = true),
        @Mapping(target = "editorId", ignore = true),
        @Mapping(target = "userId", ignore = true),
        @Mapping(target = "userName", ignore = true),
        @Mapping(target = "actionType", ignore = true),
        @Mapping(target = "description", ignore = true),
        @Mapping(target = "actionTime", ignore = true),
        @Mapping(target = "createTime", ignore = true)
    })
    InstinfoUeditorLogVO toInstinfoUeditorLogVO(InstinfoUeditorLogPO po);
    List<InstinfoUeditorLogVO> toInstinfoUeditorLogVOList(List<InstinfoUeditorLogPO> poList);

    // ========== StepsettingUeditor PO/VO ==========
    @Mappings({
        @Mapping(target = "settingId", ignore = true),
        @Mapping(target = "editorConfig", ignore = true),
        @Mapping(target = "conditions", ignore = true),
        @Mapping(target = "description", ignore = true),
        @Mapping(target = "status", ignore = true),
        @Mapping(target = "updateTime", ignore = true)
    })
    StepsettingUeditorVO toStepsettingUeditorVO(StepsettingUeditorPO po);
    List<StepsettingUeditorVO> toStepsettingUeditorVOList(List<StepsettingUeditorPO> poList);

    // ========== UserStampPng PO/VO ==========
    @Mappings({
        @Mapping(target = "stampId", ignore = true),
        @Mapping(target = "stampPath", ignore = true),
        @Mapping(target = "stampType", ignore = true),
        @Mapping(target = "width", ignore = true),
        @Mapping(target = "height", ignore = true),
        @Mapping(target = "status", ignore = true),
        @Mapping(target = "updateTime", ignore = true)
    })
    UserStampPngVO toUserStampPngVO(UserStampPngPO po);
    List<UserStampPngVO> toUserStampPngVOList(List<UserStampPngPO> poList);

    /**
     * 2 第 6 批 DDD 分层整改：接收领域模型 UserStampPng（UserStampPngRepository 端口出参）。
     * <p>
     * 字段映射与上方 {@code toUserStampPngVO(UserStampPngPO)} 逐字对齐：
     * VO 上 {@code stampId / stampPath / stampType / width / height / status / updateTime}
     * 七个字段在 PO 侧本就无来源（PO 侧被 @Mapping ignore），这里同样保持 null，
     * 保证给前端的 JSON 契约不变；PO 侧的 {@code stampName / stampUrl} 在 VO 上无对应字段，同样丢弃。
     * <p>
     * 旧 PO 重载保留不动，供尚未迁移的调用点继续使用。
     */
    default UserStampPngVO toUserStampPngVOFromDomain(
            org.flowengine.workflow.domain.model.workflow.UserStampPng po) {
        if (po == null) {
            return null;
        }
        UserStampPngVO vo = new UserStampPngVO();
        vo.setId(po.getId());
        vo.setUserId(po.getUserId());
        vo.setUserName(po.getUserName());
        vo.setIsDefault(po.getIsDefault());
        vo.setCreateTime(po.getCreateTime());
        vo.setDelFlag(po.getDelFlag());
        return vo;
    }

    // ========== InstinfoUeditor 领域模型/VO（ 第 6 批）============
    // 领域模型字段与 PO 逐字同名同序，故 @Mappings 的 ignore 清单与上方 PO 版本完全一致；
    // 旧 PO 重载保留不动，供尚未迁移的调用点继续使用。
    @Mappings({
        @Mapping(target = "editorId", ignore = true),
        @Mapping(target = "stepId", ignore = true),
        @Mapping(target = "userId", ignore = true),
        @Mapping(target = "userName", ignore = true)
    })
    InstinfoUeditorVO toInstinfoUeditorVOFromDomain(
            org.flowengine.workflow.domain.model.workflow.InstinfoUeditor domain);
    List<InstinfoUeditorVO> toInstinfoUeditorVOListFromDomain(
            List<org.flowengine.workflow.domain.model.workflow.InstinfoUeditor> domainList);

    // ========== InstinfoUeditorStamp 领域模型/VO（ 第 6 批）============
    @Mappings({
        @Mapping(target = "stampId", ignore = true),
        @Mapping(target = "editorId", ignore = true),
        @Mapping(target = "stampName", ignore = true),
        @Mapping(target = "stampPath", ignore = true),
        @Mapping(target = "userId", ignore = true),
        @Mapping(target = "userName", ignore = true),
        @Mapping(target = "stampTime", ignore = true)
    })
    InstinfoUeditorStampVO toInstinfoUeditorStampVOFromDomain(
            org.flowengine.workflow.domain.model.workflow.InstinfoUeditorStamp domain);
    List<InstinfoUeditorStampVO> toInstinfoUeditorStampVOListFromDomain(
            List<org.flowengine.workflow.domain.model.workflow.InstinfoUeditorStamp> domainList);

    // ========== InstinfoUeditorLog 领域模型/VO（ 第 6 批）============
    @Mappings({
        @Mapping(target = "logId", ignore = true),
        @Mapping(target = "editorId", ignore = true),
        @Mapping(target = "userId", ignore = true),
        @Mapping(target = "userName", ignore = true),
        @Mapping(target = "actionType", ignore = true),
        @Mapping(target = "description", ignore = true),
        @Mapping(target = "actionTime", ignore = true),
        @Mapping(target = "createTime", ignore = true)
    })
    InstinfoUeditorLogVO toInstinfoUeditorLogVOFromDomain(
            org.flowengine.workflow.domain.model.workflow.InstinfoUeditorLog domain);
    List<InstinfoUeditorLogVO> toInstinfoUeditorLogVOListFromDomain(
            List<org.flowengine.workflow.domain.model.workflow.InstinfoUeditorLog> domainList);

    // ========== StepsettingUeditor 领域模型/VO（ 第 6 批）============
    @Mappings({
        @Mapping(target = "settingId", ignore = true),
        @Mapping(target = "editorConfig", ignore = true),
        @Mapping(target = "conditions", ignore = true),
        @Mapping(target = "description", ignore = true),
        @Mapping(target = "status", ignore = true),
        @Mapping(target = "updateTime", ignore = true)
    })
    StepsettingUeditorVO toStepsettingUeditorVOFromDomain(
            org.flowengine.workflow.domain.model.workflow.StepsettingUeditor domain);
    List<StepsettingUeditorVO> toStepsettingUeditorVOListFromDomain(
            List<org.flowengine.workflow.domain.model.workflow.StepsettingUeditor> domainList);

    // ========== InstInfo PO/VO ==========
    @Mappings({
            @Mapping(target = "userId", ignore = true),
            @Mapping(target = "userName", ignore = true),
            @Mapping(target = "deptName", ignore = true),
            @Mapping(target = "curhandler", ignore = true)
    })
    InstInfoVO toInstInfoVO(InstInfoPO po);
    List<InstInfoVO> toInstInfoVOList(List<InstInfoPO> poList);
    
    // 领域模型转换方法（手动调用）
    default InstInfoVO toInstInfoVOFromDomain(ProcessInstance processInstance) {
        if (processInstance == null) {
            return null;
        }
        InstInfoVO vo = new InstInfoVO();
        vo.setInstId(processInstance.getId());
        vo.setProcId(processInstance.getProcessDefinitionId());
        vo.setProcKey(processInstance.getProcessDefinitionKey());
        vo.setStarter(processInstance.getStarter() != null ? processInstance.getStarter() : processInstance.getStartUserId());
        vo.setStartime(processInstance.getStartTime());
        vo.setName(processInstance.getName());
        vo.setStatus(processInstance.getStatus() != null ? Integer.parseInt(processInstance.getStatus()) : null);
        vo.setHoldUpStatus(processInstance.getHoldUpStatus());
        vo.setTimeOutStatus(processInstance.getTimeOutStatus());
        vo.setDeleteStatus(processInstance.getDeleteStatus());
        vo.setWorkNameExpression(processInstance.getWorkNameExpression());
        vo.setStepFormInfo(processInstance.getStepFormInfo());
        vo.setUrgency(processInstance.getUrgency());
        // 忽略的复杂字段：deptName, curhandler, userId, userName, num, processName, excelTotalAddress, excelMonthAddress, formId, frmVer, taskid, sn
        return vo;
    }
    
    default List<InstInfoVO> toInstInfoVOListFromDomain(List<ProcessInstance> processInstances) {
        if (processInstances == null) {
            return List.of();
        }
        return processInstances.stream()
                .map(this::toInstInfoVOFromDomain)
                .collect(java.util.stream.Collectors.toList());
    }

    // InstInfo领域模型转换方法（2026-09-05新增）
    // 开发时间：2026-09-05
    // 作者：chenweihua
    // 说明：将 InstInfo 领域模型转换为 InstInfoVO，用于应用层数据传输
    default InstInfoVO toInstInfoVOFromInstInfo(org.flowengine.workflow.domain.model.instance.InstInfo instInfo) {
        if (instInfo == null) {
            return null;
        }
        InstInfoVO vo = new InstInfoVO();
        vo.setInstId(instInfo.getInstId());
        vo.setProcId(instInfo.getProcId());
        vo.setProcKey(instInfo.getProcKey());
        vo.setStarter(instInfo.getStarter());
        vo.setStartime(instInfo.getCreateTime());
        vo.setName(instInfo.getName());
        vo.setStatus(instInfo.getStatus());
        vo.setDeleteStatus(instInfo.getDeleteStatus());
        vo.setDelFlag(instInfo.getDelFlag());
        vo.setSn(instInfo.getSn());
        vo.setProcessName(instInfo.getName());
        // 开发时间：2026-09-11 作者：chenweihua — 恢复 InstInfo 业务字段映射
        vo.setFormId(instInfo.getFormId());
        vo.setFrmVer(instInfo.getFrmVer());
        vo.setTaskid(instInfo.getTaskid());
        vo.setUrgency(instInfo.getUrgency());
        vo.setBusinessType(instInfo.getBusinessType());
        vo.setBusinessKey(instInfo.getBusinessKey());
        // InstInfo领域模型暂不包含以下字段，保留默认值
        vo.setHoldUpStatus(null);
        vo.setTimeOutStatus(null);
        vo.setWorkNameExpression(null);
        return vo;
    }

    default List<InstInfoVO> toInstInfoVOListFromInstInfo(List<org.flowengine.workflow.domain.model.instance.InstInfo> instInfoList) {
        if (instInfoList == null) {
            return java.util.Collections.emptyList();
        }
        return instInfoList.stream()
                .map(this::toInstInfoVOFromInstInfo)
                .collect(java.util.stream.Collectors.toList());
    }

    /**
     * 2 第 6 批新增：InstInfo 领域模型 → InstInfoVO，字段集与上方 MapStruct
     * 生成的 {@code toInstInfoVO(InstInfoPO)} <b>逐字一一对应</b>（含 userId / userName /
     * deptName / curhandler 四个被 ignore 的字段保持 null）。
     * <p>
     * <b>为什么不直接用 {@link #toInstInfoVOFromInstInfo(org.flowengine.workflow.domain.model.instance.InstInfo)}</b>：
     * 那是一个更早写的精简版映射，把 {@code startime} 映射成了 {@code createTime}、
     * {@code processName} 映射成了 {@code name}，并且不设num / modelid / currentStepId /
     * currentStepName / stepid / excel 地址 / tenantId / createTime / updateTime /
     * holdUpStatus / timeOutStatus / workNameExpression。
     * 收藏列表等直接返回给前端的场景依赖完整字段集，换过去会静默丢字段，故另起本方法。
     * <p>
     * 上方两个旧方法按约定均保留，不删。
     */
    default InstInfoVO toInstInfoVOFromInstInfoFull(
            org.flowengine.workflow.domain.model.instance.InstInfo instInfo) {
        if (instInfo == null) {
            return null;
        }
        InstInfoVO vo = new InstInfoVO();
        vo.setId(instInfo.getId());
        vo.setInstId(instInfo.getInstId());
        vo.setName(instInfo.getName());
        vo.setSn(instInfo.getSn());
        vo.setStartime(instInfo.getStartime());
        vo.setStarter(instInfo.getStarter());
        vo.setUrgency(instInfo.getUrgency());
        vo.setNum(instInfo.getNum());
        vo.setWorkNameExpression(instInfo.getWorkNameExpression());
        vo.setStepFormInfo(instInfo.getStepFormInfo());
        vo.setProcessName(instInfo.getProcessName());
        vo.setStatus(instInfo.getStatus());
        vo.setHoldUpStatus(instInfo.getHoldUpStatus());
        vo.setTimeOutStatus(instInfo.getTimeOutStatus());
        vo.setDeleteStatus(instInfo.getDeleteStatus());
        vo.setExcelTotalAddress(instInfo.getExcelTotalAddress());
        vo.setExcelMonthAddress(instInfo.getExcelMonthAddress());
        vo.setProcId(instInfo.getProcId());
        vo.setProcKey(instInfo.getProcKey());
        vo.setModelid(instInfo.getModelid());
        vo.setCurrentStepId(instInfo.getCurrentStepId());
        vo.setCurrentStepName(instInfo.getCurrentStepName());
        vo.setTaskid(instInfo.getTaskid());
        vo.setStepid(instInfo.getStepid());
        vo.setBusinessKey(instInfo.getBusinessKey());
        vo.setBusinessType(instInfo.getBusinessType());
        vo.setFormId(instInfo.getFormId());
        vo.setFrmVer(instInfo.getFrmVer());
        vo.setTenantId(instInfo.getTenantId());
        vo.setCreateTime(instInfo.getCreateTime());
        vo.setUpdateTime(instInfo.getUpdateTime());
        vo.setDelFlag(instInfo.getDelFlag());
        // userId / userName / deptName / curhandler 在旧 PO→VO 映射里被 @Mapping(ignore = true) 显式忽略，
        // 旧 InstInfoPO 上也没有可直传的对应来源，故这里同样保持 null。
        return vo;
    }

    default Integer booleanToInteger(Boolean value) {
        if (value == null) {
            return null;
        }
        return value ? 1 : 0;
    }

    default Integer stringStatusToInteger(String status) {
        if (status == null) {
            return null;
        }
        try {
            return Integer.parseInt(status);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * 把 SaToken 风格的 userId 字符串解析为 Long。
     * <p>
     * 历史背景：flowengine-workflow 表的 create_by/update_by 字段被存成 "sys_user:1" / "1" 两种形态
     * （前者是 RuoYi/SaToken 的 LoginHelper 写入，后者是早期任务手动写入）。直接
     * {@code Long.parseLong(value)} 在 "sys_user:1" 上会抛 NumberFormatException。
     * 这里统一剥前缀后转 Long；解析失败（含 null/空串/无法识别的格式）返回 null，
     * 保证 VO 永远不为 null 异常炸掉。
     */
    default Long parseSaTokenUserId(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String v = value.trim();
        int colonIdx = v.indexOf(':');
        if (colonIdx >= 0 && colonIdx < v.length() - 1) {
            v = v.substring(colonIdx + 1);
        }
        try {
            return Long.parseLong(v);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
