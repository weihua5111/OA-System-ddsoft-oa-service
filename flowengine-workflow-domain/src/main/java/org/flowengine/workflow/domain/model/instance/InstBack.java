package org.flowengine.workflow.domain.model.instance;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 流程退回记录领域模型（对应 fe_wf_inst_back 表）。
 *
 * <p>AD-002 第二批（ProcessRejectApplicationService 注入端口化）新增：
 * 应用层由直连 InstBackMapper 改为走 {@code InstBackRepository} 端口后，
 * PO 不再出 infrastructure，按 InstBackPO 字段集（含顺序）平移到领域模型。
 *
 * <p>PO 上的 MyBatis-Plus 注解（@TableName/@TableId）不带入领域；
 * 字段名 / 类型与 PO 逐字一致，转换不做任何重命名或裁剪。
 */
@Data
public class InstBack {

    /** 主键（数据库 ASSIGN_ID 生成） */
    private Long id;

    /** 实例ID */
    private String instId;

    /** 退回步骤ID */
    private String fromStepId;

    /** 退回步骤名称 */
    private String fromStepName;

    /** 退回人ID */
    private String fromUserId;

    /** 被退回步骤ID */
    private String toStepId;

    /** 被退回步骤名称 */
    private String toStepName;

    /** 被退回人ID */
    private String toUserId;

    /** 退回时间 */
    private LocalDateTime backTime;

    /** 退回后任务ID */
    private String toTaskId;

    /** 退回意见 */
    private String opinion;

    /** 退回类型 */
    private Integer backType;

    /** 退回人姓名 */
    private String fromUserName;

    /** 被退回人姓名 */
    private String toUserName;

    /** 创建时间 */
    private LocalDateTime createTime;
}