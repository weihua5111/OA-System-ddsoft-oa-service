package org.flowengine.workflow.application.workflow.converter;

import org.flowengine.workflow.application.workflow.vo.InstBackVO;
import org.flowengine.workflow.application.workflow.vo.InstCCVO;
import org.flowengine.workflow.application.workflow.vo.InstInfoVO;
import org.flowengine.workflow.application.workflow.vo.InstUrgeVO;
import org.flowengine.workflow.application.workflow.vo.ProcTaskVO;
import org.flowengine.workflow.application.workflow.vo.UrgeRecordVO;
import org.flowengine.workflow.application.workflow.vo.ExternalConfigVO;
import org.flowengine.workflow.application.workflow.vo.WorkflowModelVO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstBackPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstCCPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstUrgePO;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcTaskPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.WfUrgeRecordPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.ExternalConfigPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowModelPO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Mappings;
import org.mapstruct.factory.Mappers;

import java.util.List;

/**
 * <b>仅测试作用域</b>的 PO→VO 映射基线（AD-002 第十六批从 {@link WorkflowPOConverter} 平移下移）。
 * <p>
 * 背景：WorkflowPOConverter 的 PO 版方法在生产代码里引用闭包为零（各 Service 已全部改用
 * FromDomain 变体），但 6 个等价性锁定测试仍以「MapStruct 按 {@code @Mappings} 生成的 PO 版实现」
 * 为口径基准做逐字段差分。为让 application 生产代码彻底断开 infrastructure 依赖，
 * 这批 PO 版方法连同其 {@code @Mappings} 注解逐字迁移到本接口，供测试继续使用；
 * 生产运行时不存在任何调用方（MapStruct 生成物只落在 test-classes，不进生产 jar）。
 * <p>
 * 纪律：本接口的注解与签名必须与迁移前的 WorkflowPOConverter 逐字一致，
 * 否则等价性测试的「旧口径」即被篡改；如需修改请先改生产口径并同步本文件。
 */
@Mapper
public interface WorkflowPoBaselineConverter {

    WorkflowPoBaselineConverter INSTANCE = Mappers.getMapper(WorkflowPoBaselineConverter.class);

    // ========== UrgeRecord PO/VO（迁移自 WorkflowPOConverter，逐字一致） ==========
    @Mappings({
        @Mapping(target = "urgeId", ignore = true),
        @Mapping(target = "message", ignore = true),
        @Mapping(target = "updateTime", ignore = true)
    })
    UrgeRecordVO toUrgeRecordVO(WfUrgeRecordPO po);
    List<UrgeRecordVO> toUrgeRecordVOList(List<WfUrgeRecordPO> poList);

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

    // ========== InstInfo PO/VO ==========
    @Mappings({
            @Mapping(target = "userId", ignore = true),
            @Mapping(target = "userName", ignore = true),
            @Mapping(target = "deptName", ignore = true),
            @Mapping(target = "curhandler", ignore = true)
    })
    InstInfoVO toInstInfoVO(InstInfoPO po);
    List<InstInfoVO> toInstInfoVOList(List<InstInfoPO> poList);

    /**
     * 与 {@code WorkflowPOConverter#parseSaTokenUserId} 同源（逐字一致），
     * 仅供上方 toWorkflowModelVO 的 expression 映射使用。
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

    /**
     * 与迁移前 {@code WorkflowPOConverter#stringStatusToInteger} 逐字一致。
     * 关键：MapStruct 会为 String→Integer 的同名直传字段（如 urgeType/priority）
     * 自动选用本接口内的匹配转换方法，缺失时会回退为裸 {@code Integer.parseInt}
     * 并对非数字码抛 NumberFormatException —— 迁移前生产接口正是靠该方法把
     * SINGLE/ALL 等码值收敛为 null，基线必须保留，否则「旧口径」被篡改。
     */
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

    /** 与迁移前 {@code WorkflowPOConverter#booleanToInteger} 逐字一致（MapStruct 隐式选用同源保障）。 */
    default Integer booleanToInteger(Boolean value) {
        if (value == null) {
            return null;
        }
        return value ? 1 : 0;
    }
}
