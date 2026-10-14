package org.flowengine.workflow.domain.model.instance;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 任务转发记录领域模型。
 *
 * <p>对应表 {@code fe_wf_forward_record}。记录任务转发历史，并保留原办理人的办理权限。
 *
 * <p><b>字段契约</b>：本模型的字段名、类型与顺序与
 * {@code org.flowengine.workflow.infrastructure.workflow.persistence.ForwardRecordPO}
 * 逐字对齐，这是本模型作为 API 序列化对象的前提——前端
 * {@code GET /workflow/task/forward/records} 等 4 个接口直接序列化本列表，
 * 任何字段改名 / 增删都会静默改变 JSON 契约。
 * 该 PO 为纯 Lombok {@code @Data}，没有「兼容 / 别名 getter」
 * （不存在 getXxx 返回另一字段、或 getIsXxx 返回 Integer 之类的隐藏契约），
 * 故不存在需要在本模型上补的等价访问器。
 *
 * <p>PO ↔ 领域模型的互转在
 * {@code org.flowengine.workflow.infrastructure.adapter.ForwardRecordRepositoryAdapter}
 * 内手写逐字段完成，不使用反射 / BeanUtils。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Data
public class ForwardRecord {

    /** 主键ID */
    private Long id;

    /** 转发记录ID */
    private String forwardRecordId;

    /** 流程实例ID */
    private String instId;

    /** 流程Key */
    private String procKey;

    /** 步骤ID */
    private String stepId;

    /** 步骤名称 */
    private String stepName;

    /** 原任务ID */
    private String taskId;

    /** 原办理人ID */
    private String fromUserId;

    /** 原办理人用户名 */
    private String fromUserName;

    /** 原办理人部门 */
    private String fromDeptName;

    /** 转发目标用户ID */
    private String toUserId;

    /** 转发目标用户名 */
    private String toUserName;

    /** 转发目标部门 */
    private String toDeptName;

    /** 转发人ID（谁转发的） */
    private String forwardUserId;

    /** 转发人用户名 */
    private String forwardUserName;

    /** 转发时间 */
    private LocalDateTime forwardTime;

    /** 转发意见 */
    private String forwardOpinion;

    /** 转发状态: 0-待处理, 1-已处理, 2-已取消 */
    private Integer forwardStatus;

    /** 处理时间 */
    private LocalDateTime handleTime;

    /** 处理结果 */
    private String handleResult;

    /** 是否保留原办理人权限: 0-不保留, 1-保留 */
    private Integer keepOriginalPermission;

    /** 原办理人是否仍可办理: 0-不可, 1-可 */
    private Integer originalCanHandle;

    /** 新任务ID（目标用户看到的任务） */
    private String newTaskId;

    /** 转发层级: 1-直接转发, 2-二次转发... */
    private Integer forwardLevel;

    /** 上级转发记录ID */
    private String parentForwardId;

    /** 流程变量快照（JSON格式） */
    private String variablesSnapshot;

    /** 抄送通知: 0-不通知, 1-通知原办理人, 2-通知双方 */
    private Integer notifyStatus;

    /** 备注 */
    private String remark;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}