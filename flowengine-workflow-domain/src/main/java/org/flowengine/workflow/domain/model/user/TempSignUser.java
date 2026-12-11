package org.flowengine.workflow.domain.model.user;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 临时会签人领域模型（对应 fe_wf_temp_sign_user 表）。
 *
 * <p>AD-002 第一批（TaskSignService 注入端口化）新增：TaskSignService 的
 * 「添加临时会签人」写入链路由直连 TempSignUserMapper 改为走
 * {@code TempSignUserRepository} 端口后，按 TempSignUserPO 字段集（含顺序）
 * 平移到领域模型，PO 的 MyBatis-Plus 注解不带入领域。
 *
 * <p>用于在会签场景下动态增加临时签收人；临时会签人不影响原会签逻辑，
 * 只作为额外审批人。
 *
 * <p>注意：getTempSignUsers / getPendingTempSignTasks 两个读方法的返回类型
 * 经 TaskApplicationService 门面直达 api 层 JSON，本批不碰门面，读侧仍走
 * TempSignUserMapper/TempSignUserPO，待门面端口化批次再收敛到本模型。
 */
@Data
public class TempSignUser {

    /** 主键ID（MyBatis-Plus ASSIGN_ID 自动生成） */
    private Long id;

    /** 临时会签人ID */
    private String tempSignUserId;

    /** 流程实例ID */
    private String instId;

    /** 流程Key */
    private String procKey;

    /** 步骤ID */
    private String stepId;

    /** 步骤名称 */
    private String stepName;

    /** 临时会签人用户ID */
    private String userId;

    /** 临时会签人用户名 */
    private String userName;

    /** 所属会签组的任务ID */
    private String taskId;

    /** 原会签任务ID */
    private String parentTaskId;

    /** 添加人ID（谁添加的） */
    private String addUserId;

    /** 添加人用户名 */
    private String addUserName;

    /** 添加时间 */
    private LocalDateTime addTime;

    /** 办理状态: 0-待办理, 1-已办理, 2-已跳过 */
    private Integer dealStatus;

    /** 办理时间 */
    private LocalDateTime dealTime;

    /** 办理意见 */
    private String dealOpinion;

    /** 审批结果 */
    private Integer approvalResult;

    /** 是否有效: 0-无效, 1-有效 */
    private Integer validStatus;

    /** 是否影响主流程: 0-不影响, 1-影响 */
    private Integer affectFlow;

    /** 备注 */
    private String remark;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}