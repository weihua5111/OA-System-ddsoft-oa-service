package org.flowengine.workflow.domain.model.instance;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 定时提交记录领域模型（对应 flow_timing_submit 表，TimingSubmitMapper 列集）。
 *
 * <p>AD-002 第十批（TimingSubmitApplicationService/TimingSubmitTask 注入端口化）新增：
 * 按 {@code TimingSubmitPO} 字段集（含顺序）逐字平移，PO 不再出 infrastructure。
 *
 * <p><b>与 {@link InstTimingSubmit} 刻意分立</b>：两者背后是两张不同的表
 * （flow_timing_submit / fe_wf_timing_submit），主键类型（String UUID / Long ASSIGN_ID）
 * 与状态类型（String 代码 / Integer）均不同源，不得合并到同一模型。
 *
 * <p>状态码语义（pending/executing/completed/cancelled/failed）与重试编排留在应用层，
 * 本模型只承载数据。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TimingSubmit {

    /** 主键ID（ASSIGN_UUID，保存时由应用层显式生成） */
    private String id;

    /** 流程实例ID */
    private String instId;

    /** 任务ID */
    private String taskId;

    /** 步骤ID */
    private String stepId;

    /** 流程定义ID */
    private String procId;

    /** 提交人用户ID */
    private String userId;

    /** 提交人登录名 */
    private String loginName;

    /** 审批意见 */
    private String opinion;

    /** 提交结果: pass=通过, reject=驳回 */
    private String result;

    /** 定时提交时间 */
    private LocalDateTime submitTime;

    /** 状态: pending=待执行, executing=执行中, completed=已完成, cancelled=已取消, failed=失败 */
    private String status;

    /** 执行时间 */
    private LocalDateTime executeTime;

    /** 失败原因 */
    private String failReason;

    /** 重试次数 */
    private Integer retryCount;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 租户ID */
    private String tenantId;

    /** 删除标志: 0=未删除, 1=已删除 */
    private Integer delFlag;
}