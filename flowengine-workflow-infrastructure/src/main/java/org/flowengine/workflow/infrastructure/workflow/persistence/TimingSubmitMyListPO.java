package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.TableField;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 定时提交「我的列表」查询结果持久化对象
 *
 * <p>用途说明：本类不是某张表的完整映射，而是 {@code fe_wf_timing_submit}
 * 与 {@code fe_wf_inst_info} 联表查询后的投影结果（projection）。
 * 放在 infrastructure 层是为了让 Mapper 不再反向依赖 application 层的 VO，
 * 由应用服务负责 PO → VO 的转换。
 *
 * @author 陈伟华 Developer
 * @since JDK 25
 */
@Data
public class TimingSubmitMyListPO {

    /** 定时提交记录ID（fe_wf_timing_submit.id） */
    @TableField("timing_id")
    private Long timingId;

    /** 流程实例ID */
    @TableField("inst_id")
    private String instId;

    /** 任务ID */
    @TableField("task_id")
    private String taskId;

    /** 流程名称（fe_wf_inst_info.process_name） */
    @TableField("proc_name")
    private String procName;

    /** 工作名称/标题（fe_wf_inst_info.name） */
    @TableField("title")
    private String title;

    /** 步骤名称 */
    @TableField("step_name")
    private String stepName;

    /** 定时提交时间 */
    @TableField("timing_submit_time")
    private LocalDateTime timingSubmitTime;

    /** 状态：0-待执行 1-已执行 2-已取消 */
    @TableField("status")
    private Integer status;

    /** 审批意见（fe_wf_timing_submit.remark） */
    @TableField("opinion")
    private String opinion;

    /** 创建时间 */
    @TableField("create_time")
    private LocalDateTime createTime;
}
