package org.flowengine.workflow.application.workflow.converter;

import org.flowengine.workflow.application.workflow.vo.*;
import org.flowengine.workflow.application.workflow.dto.ProcessDefinitionDTO;
import org.flowengine.workflow.domain.model.instance.ProcessInstance;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Mappings;
import org.mapstruct.factory.Mappers;

import java.util.List;

/**
 * 领域模型到VO的转换器接口 - 使用MapStruct高性能转换
 * <p>
 * 2026-12-13 AD-002 第十六批（B 段收官）：本接口的全部 PO 版方法按引用闭包取证收口——
 * 生产代码零调用方的（MonitorStat/InstTimingSubmit/ShareStepConfig/Bookmark/Attachment/Opinion/
 * ProcOpinion/RelatedData/InstRelatedData/Stamp/Subscribe/Favorite/UrgencyChangeLog/ProcSetting/
 * ProcDef/InstBack 单条/InstCC 单条/Comment/WorkflowBadge/ProcessDefinitionVO/ProcessDefinitionDTO/
 * FlowLedgerColumn/InstinfoUeditor 三件套/StepsettingUeditor/UserStampPng/InstInfo 列表等）随死代码删除；
 * 仅被等价性锁定测试消费的 8 组方法逐字迁移到测试作用域的
 * {@code WorkflowPoBaselineConverter}（test 源码树，不进生产 jar）。
 * 自此 application 生产代码不再引用任何基础设施模块（workflow 域 infra）类型。
 */
@Mapper(componentModel = "spring")
public interface WorkflowPOConverter {

    WorkflowPOConverter INSTANCE = Mappers.getMapper(WorkflowPOConverter.class);

    // ========== MonitorStat 领域模型/VO 转换 ==========
    // 第 6 批 DDD 分层整改：接收领域模型 MonitorStat（MonitorStatRepository 端口出参）。
    // 原 toMonitorStatVO(MonitorStatPO)/List PO 版生产零调用，第十六批随死代码删除。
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
    // 字段映射与已删除的 toInstTimingSubmitVO(InstTimingSubmitPO) MapStruct 生成结果逐字对齐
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

    // ========== Bookmark 领域模型/VO ==========
    /**
     * 2 第 6 批 DDD 分层整改：接收领域模型 WorkflowBookmark（WorkflowBookmarkRepository 端口出参）。
     * 字段映射与已删除的 toBookmarkVO(WorkflowBookmarkPO) 生成结果逐字对齐
     * （userName/procName 无来源保持 null）。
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

    // ========== Attachment 领域模型/VO ==========
    /**
     * 2 第 6 批新增：接收领域模型 Attachment（AttachmentRepository 端口出参）。
     * <p>
     * 字段映射与已删除的 {@code toAttachmentVO(AttachmentPO)} MapStruct 生成结果逐项对齐
     * （attachmentId←fileId，其余同名直传，fileType 不设值），
     * 让 AttachmentService 换用领域端口后前端拿到的 JSON 契约保持不变。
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

    // ========== Opinion 领域模型/VO ==========
    /**
     * 2 第 6 批新增：接收领域模型 Opinion（OpinionRepository 端口出参）。
     * 原 PO 版 toOpinionVOFromPo(OpinionPO)/toOpinionVOList(List&lt;OpinionPO&gt;)
     * 生产零调用，第十六批随死代码删除。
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

    // ========== ProcOpinion 领域模型/VO ==========
    /**
     * 领域意见（已按协同工作配置过滤/脱敏）转旧流程任务 VO。
     * opinionType 在领域模型里是 Integer，需走字符串代码转换而不是直接 String.valueOf。
     * 原 PO 版 toProcOpinionVO(ProcOpinionPO)/toProcOpinionVOList 生产零调用，第十六批随死代码删除。
     */
    @Mappings({
        @Mapping(target = "opinionType", source = "opinionTypeStr"),
        @Mapping(target = "postTime", source = "createTime")
    })
    ProcOpinionVO toProcOpinionVO(org.flowengine.workflow.domain.model.opinion.Opinion opinion);
    List<ProcOpinionVO> toProcOpinionVOListFromDomain(List<org.flowengine.workflow.domain.model.opinion.Opinion> opinionList);

    // ========== RelatedData 领域模型/VO ==========
    /**
     * 2 第 6 批新增：接收领域模型 WorkflowRelatedData（WorkflowRelatedDataRepository 端口出参）。
     * 字段映射与已删除的 toRelatedDataVO(WorkflowRelatedDataPO) 生成结果逐字对齐。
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

    // ========== InstRelatedData 领域模型/VO (兼容oa-jees…系统) ==========
    /**
     * 2 第 6 批新增：接收领域模型 InstRelatedData（InstRelatedDataRepository 端口出参）。
     * 字段映射与已删除的 toRelatedDataVOFromInst(InstRelatedDataPO) 生成结果逐字对齐（dataValue 取 dataContent）。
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

    // ========== Stamp 领域模型/VO ==========
    /**
     * 2 第 6 批 DDD 分层整改：接收领域模型 WorkflowStamp（WorkflowStampRepository 端口出参）。
     * 字段映射与已删除的 toStampVO(WorkflowStampPO) 生成结果逐字对齐（isDefault 走 booleanToInteger）。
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

    // ========== Subscribe/Favorite PO/VO ==========
    // 原 toSubscribeVO(WfSubscribePO)/toFavoriteVO(WfFavoritePO) 及 List 版生产零调用
    // （SubscriptionApplicationService 已内置领域私有映射方法），第十六批随死代码删除。

    // ========== UrgeRecord 领域模型/VO ==========
    /**
     * 20261212：AD-002 第七批。催办记录 领域模型 → VO，
     * 字段集与已删除的 MapStruct 生成的 {@code toUrgeRecordVO(WfUrgeRecordPO)}
     * （基线已平移至测试作用域 WorkflowPoBaselineConverter）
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

    // ========== UrgencyChangeLog 领域模型/VO ==========
    /**
     * 20261212-chenweihua：AD-002 第三批。紧急程度变更日志 领域模型 → VO，
     * 字段集与已删除的 MapStruct 生成的 {@code toUrgencyChangeLogVO(WfUrgencyChangeLogPO)}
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

    // ========== ProcTask 领域模型/VO ==========
    /**
     * AD-002 第十批：领域模型 ProcTask（ProcTaskRepository 端口出参）转 VO。
     * 字段映射与基线 toProcTaskVO(ProcTaskPO)（第十六批起仅存于测试作用域
     * WorkflowPoBaselineConverter）逐字对齐（10 个 ignore 保持，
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

    // ========== ProcSetting 领域模型/VO 转换 ==========
    // 第6批 DDD 分层整改：将 ProcSettingPO 替换为 ProcSetting 领域模型，
    // 字段映射与已删除的 toProcSettingVO(ProcSettingPO) 生成结果逐字对齐
    // （description 无来源保持 null，createBy 走 parseSaTokenUserId 解析 SaToken 风格字符串）。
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

    // ========== ProcDef 领域模型/VO ==========
    /**
     * 2 第 6 批 DDD 分层整改：接收领域模型 ProcDef（ProcDefRepository 端口出参）。
     * 字段映射与已删除的 toProcDefVO(ProcDefPO) 生成结果逐字对齐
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

    // ========== InstBack 领域模型/VO ==========
    /**
     * AD-002 第十五批：领域模型 InstBack（InstBackRepository 端口出参）转 VO。
     * 字段映射与基线 {@code toInstBackVO(InstBackPO)}（第十六批起仅存于测试作用域
     * WorkflowPoBaselineConverter）生成结果逐字对齐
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

    // ========== InstCC 领域模型/VO ==========
    /**
     * AD-002 第十五批：领域模型 InstCc（InstCcRepository 端口出参）转 VO。
     * 字段映射与基线 {@code toInstCCVO(InstCCPO)}（第十六批起仅存于测试作用域
     * WorkflowPoBaselineConverter）生成结果逐字对齐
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

    // ========== InstUrge 领域模型/VO ==========
    /**
     * AD-002 第十批：领域模型 InstUrge（InstUrgeRepository 端口出参）转 VO。
     * 字段映射与基线 toInstUrgeVO(InstUrgePO)（第十六批起仅存于测试作用域
     * WorkflowPoBaselineConverter）逐字对齐（6 个 ignore 保持）。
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
    // 原 toCommentVO(CommentPO)/toCommentVOList 生产零调用
    // （CommentService 已内置领域私有映射方法），第十六批随死代码删除。

    // ========== WorkflowBadge 领域模型/VO ==========
    /**
     * 2 第 6 批 DDD 分层整改：接收领域模型 WorkflowBadge（WorkflowBadgeRepository 端口出参）。
     * 字段映射与已删除的 toWorkflowBadgeVO(WorkflowBadgePO) 生成结果逐字对齐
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

    // ========== ProcessDefinition (ProcInfo) 领域模型/DTO（AD-002 第五批端口化） ==========
    // 原 toProcessDefinitionVO(ProcInfoPO)/List 与 toProcessDefinitionDTO(ProcInfoPO)/List
    // 生产零调用，第十六批随死代码删除；ignore 清单如下逐字保留于 FromDomain 版。
    // ignore 清单与已删除的 ProcInfoPO 版本逐字一致；domain ProcInfo 与 PO 的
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

    // ========== WorkflowModel 领域模型/VO（AD-002 第八批端口化） ==========
    // ignore/显式映射清单与测试作用域基线 WorkflowPoBaselineConverter#toWorkflowModelVO
    // 逐字一致；domain WorkflowModel 与 PO 字段同名同型（52 字段平移），MapStruct 生成映射等价。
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

    // ========== ExternalConfig 领域模型/VO ==========
    /**
     * 20261212：AD-002 第九批。外部系统配置 领域模型 → VO，
     * 字段集与基线 MapStruct 生成的 {@code toExternalConfigVO(ExternalConfigPO)}
     * （第十六批起仅存于测试作用域 WorkflowPoBaselineConverter）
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
    // 原 toFlowLedgerColumnVO(FlowLedgerColumnPO)/List 生产零调用，第十六批随死代码删除。

    // ========== InstinfoUeditor 领域模型/VO（ 第 6 批）============
    // 领域模型字段与 PO 逐字同名同序，故 @Mappings 的 ignore 清单与已删除的 PO 版本完全一致。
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

    // ========== UserStampPng 领域模型/VO ==========
    /**
     * 2 第 6 批 DDD 分层整改：接收领域模型 UserStampPng（UserStampPngRepository 端口出参）。
     * <p>
     * 字段映射与已删除的 {@code toUserStampPngVO(UserStampPngPO)} MapStruct 生成结果逐字对齐：
     * VO 上 {@code stampId / stampPath / stampType / width / height / status / updateTime}
     * 七个字段在 PO 侧本就无来源（PO 侧被 @Mapping ignore），这里同样保持 null，
     * 保证给前端的 JSON 契约不变；PO 侧的 {@code stampName / stampUrl} 在 VO 上无对应字段，同样丢弃。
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

    // ========== InstInfo VO（领域模型） ==========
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
     * 2 第 6 批新增：InstInfo 领域模型 → InstInfoVO，字段集与基线 MapStruct
     * 生成的 {@code toInstInfoVO(InstInfoPO)}（第十六批起仅存于测试作用域
     * WorkflowPoBaselineConverter）<b>逐字一一对应</b>（含 userId / userName /
     * deptName / curhandler 四个被 ignore 的字段保持 null）。
     * <p>
     * <b>为什么不直接用 {@link #toInstInfoVOFromInstInfo(org.flowengine.workflow.domain.model.instance.InstInfo)}</b>：
     * 那是一个更早写的精简版映射，把 {@code startime} 映射成了 {@code createTime}、
     * {@code processName} 映射成了 {@code name}，并且不设num / modelid / currentStepId /
     * currentStepName / stepid / excel 地址 / tenantId / createTime / updateTime /
     * holdUpStatus / timeOutStatus / workNameExpression。
     * 收藏列表等直接返回给前端的场景依赖完整字段集，换过去会静默丢字段，故另起本方法。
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
