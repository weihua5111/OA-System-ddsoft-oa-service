package org.flowengine.workflow.domain.model.instance;

import lombok.Data;
import lombok.Builder;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.time.LocalDateTime;

/**
 * 流程实例信息领域模型（对应 fe_wf_inst_info 表只读子集）
 * <p>
 * 仅包含分类统计场景所需的字段，后续阶段扩展实例管理时再补全。
 *
 * @author 陈伟华
 * @date 2026-09-04
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InstInfo {

    /** 主键 */
    private Long id;

    /** 实例 ID */
    private String instId;

    /** 流程名称 */
    private String name;

    /** 流水号 */
    private String sn;

    /** 发起人 */
    private String starter;

    /** 实例状态: 1-申请, 2-执行中, 3-已办结 */
    private Integer status;

    /** 删除状态: 0-未删除, 1-已删除 */
    private Integer deleteStatus;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;

    /** 流程定义 ID */
    private String procId;

    /** 流程键 */
    private String procKey;

    /** 模型ID（fe_wf_model.id，对应 step_setting.model_id） */
    private String modelid;

    /** 当前步骤ID */
    private String currentStepId;

    /** 当前步骤名称 */
    private String currentStepName;

    /** 创建时间 */
    private LocalDateTime createTime;

    // ==================== 业务字段（2026-09-05 扩展） ====================
    // 开发时间：2026-09-05
    // 作者：chenweihua
    // 说明：为支持应用层业务查询，扩展以下业务字段
    // 这些字段对应 fe_wf_inst_info 表中的业务字段，用于流程实例的业务属性管理

    /** 紧急程度：普通/紧急/非常紧急 */
    private String urgency;

    /** 业务类型：标识流程实例所属的业务分类 */
    private String businessType;

    /** 业务键：关联业务系统的唯一标识 */
    private String businessKey;

    /** 表单ID：流程实例关联的表单标识 */
    private String formId;

    /** 表单版本：流程实例关联的表单版本号 */
    private String frmVer;

    /** 任务ID：流程实例关联的任务标识 */
    private String taskid;

    // ==================== ADR-0010 快照字段 ====================

    /** 启动时引用的 fe_wf_process_definition.id */
    private Long procDefinitionDbId;

    /** 启动那一刻 step_settings 的 JSON 快照 */
    private String snapshotStepSettings;

    /** 启动那一刻 form_config 的 JSON 快照 */
    private String snapshotFormConfig;

    /** 启动那一刻 button_config 的 JSON 快照 */
    private String snapshotButtonConfig;

    /** 启动那一刻 人员规则的 JSON 快照 */
    private String snapshotParticipantRules;

    /** 启动那一刻 定时规则的 JSON 快照 */
    private String snapshotTimingRules;

    /** 启动那一刻 引导配置的 JSON 快照 */
    private String snapshotGuideConfig;

    /** 启动时的 BPMN XML 快照 */
    private String bpmnXmlSnapshot;

    /** 本实例启动时的快照 SHA-256 */
    private String snapshotHash;

    // ==================== 20261013-A0-2 新增 ====================
    // 全局搜索的"实例"结果项要展示发起时间(start_time)与更新时间(update_time)，
    // 原 GlobalSearchApplicationService 直接读 InstInfoPO 拿这两个值；
    // 改成走领域端口后 PO 不再出 infrastructure，故在此补上这两个只读字段，
    // 否则搜索结果的 createTime/updateTime 会退化成空串（行为漂移）。

    /** 发起时间（fe_wf_inst_info.start_time） */
    private LocalDateTime startime;

    /** 更新时间（fe_wf_inst_info.update_time） */
    private LocalDateTime updateTime;
}
