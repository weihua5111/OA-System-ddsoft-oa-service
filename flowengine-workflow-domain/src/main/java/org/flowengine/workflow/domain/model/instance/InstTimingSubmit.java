package org.flowengine.workflow.domain.model.instance;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 流程实例定时提交领域模型 - 对应 fe_wf_timing_submit 表
 * <p>
 * 字段与 {@code InstTimingSubmitPO} 逐字同名同序，含非规范拼写不做改名。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InstTimingSubmit {

    /** 主键 */
    private Long id;

    /** 流程实例ID */
    private String instId;

    /** 流程定义ID */
    private String procId;

    /** 步骤ID */
    private String stepId;

    /** 步骤实例ID */
    private String stepInstanceId;

    /** 定时提交时间 */
    private LocalDateTime submitTime;

    /** 任务ID */
    private String taskId;

    /** 提交人 */
    private String submitUser;

    /** 提交状态: 0-待执行, 1-已执行, 2-已取消 */
    private Integer status;

    /** 表单数据JSON */
    private String formData;

    /** 备注 */
    private String remark;

    /** 租户ID */
    private Long tenantId;

    /** 创建人 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新人 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;
}
