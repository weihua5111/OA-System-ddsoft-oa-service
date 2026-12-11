package org.flowengine.workflow.domain.model.user;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 步骤会签人员领域模型（对应 fe_wf_step_sign_user 表）。
 *
 * <p>AD-002 第一批（TaskSignService 注入端口化）新增：TaskSignService 由直连
 * StepSignUserMapper 改为走 {@code StepSignUserRepository} 端口后，PO 不再出
 * infrastructure，按 StepSignUserPO 字段集（含顺序）平移到领域模型。
 *
 * <p>保留两处与 PO 逐字一致的 setter/getter 语义：
 * <ul>
 *   <li>{@link #setStepSignUserId(String)} 的 UUID 兜底（step_sign_user_id 列 NOT NULL，
 *       调用方没传时自动生成，避免落库报错）；</li>
 *   <li>getInstid/setInstid、getStepid/setStepid 兼容访问器（加签链路沿用的旧命名，
 *       与 instId/stepId 是同一字段的两种读法，不做口径转换）。</li>
 * </ul>
 *
 * <p>PO 上的 MyBatis-Plus 注解（@TableName/@TableId/@TableField）与 oa-jeesite
 * 兼容 null getter（getOpinion/getTaskName/getDealResult，本端口链路无消费方）不带入领域。
 */
@Data
public class StepSignUser {

    /** 主键（数据库序列生成，插入时不落列） */
    private Long id;

    /** 主键ID */
    private String stepSignUserId;

    /**
     * fe_wf_step_sign_user.step_sign_user_id 是 NOT NULL，
     * 调用方没传时自动生成 UUID（与 StepSignUserPO 的兜底语义逐字一致）。
     * @Data Lombok 不会重写已有 setter，因此本方法可生效。
     */
    public void setStepSignUserId(String stepSignUserId) {
        this.stepSignUserId = (stepSignUserId == null || stepSignUserId.isEmpty())
                ? java.util.UUID.randomUUID().toString().replace("-", "")
                : stepSignUserId;
    }

    public String getStepSignUserId() {
        return this.stepSignUserId;
    }

    /** 实例ID */
    private String instId;

    /** 流程Key（表实有 proc_key 列，自定义 SQL 正常读写；MyBatis-Plus 自动 CRUD 不维护它） */
    private String procKey;

    /** 步骤ID */
    private String stepId;

    /** 办理人ID */
    private String userId;

    /** 办理人类型: 1-主办人, 2-经办人 */
    private Integer userType;

    /** 排序号 */
    private Integer sortNo;

    /** 办理状态: 0-未办理, 1-已办理 */
    private Integer dealStatus;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 查看时间 */
    private LocalDateTime readTime;

    /** 办理时间 */
    private LocalDateTime dealTime;

    /** 显示状态: 0-不显示, 1-显示 */
    private Integer showStatus;

    /** 跳过状态: 0-否, 1-是 */
    private Integer jumpStatus;

    /** 临时经办人状态: 0-否, 1-是 */
    private Integer tempStatus;

    /** 转交状态: 0-否, 1-是 */
    private Integer transferStatus;

    /** 任务ID */
    private String taskId;

    /** 催办次数 */
    private Integer urgeNum;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;

    /**
     * 业务版本号（step_sign_user 创建时所属 fe_wf_model.proc_version。
     * 用于把待办锁到启动时的版本，避免新部署版本污染老实例的待办处理。
     */
    private Integer procVersion;

    /**
     * 模型ID（step_sign_user 创建时所属 fe_wf_model.id。
     * 冗余存储，便于按 model.id 反查对应版本的 step_setting 配置。
     */
    private String modelId;

    // ==================== 兼容旧命名访问器（与 PO 逐字一致） ====================
    // 注意：Lombok 按「忽略大小写」判重，getInstid/setInstid/getStepid/setStepid
    // 已存在时不再生成 getInstId/setInstId/getStepId/setStepId（与 StepSignUserPO
    // 的实际方法面一致），故 instId/stepId 一律经 instid/stepid 访问器读写，
    // getStepId 与 PO 一样显式声明。

    /** 兼容旧系统 getInstid() */
    public String getInstid() {
        return this.instId;
    }

    /** 兼容旧系统 setInstid() */
    public void setInstid(String instid) {
        this.instId = instid;
    }

    /** 兼容旧系统 getStepid() */
    public String getStepid() {
        return this.stepId;
    }

    /** 兼容旧系统 setStepid() */
    public void setStepid(String stepid) {
        this.stepId = stepid;
    }

    /** Getter for stepId（与 PO 一致显式声明，Lombok 因 setStepid 判重不生成） */
    public String getStepId() {
        return this.stepId;
    }
}