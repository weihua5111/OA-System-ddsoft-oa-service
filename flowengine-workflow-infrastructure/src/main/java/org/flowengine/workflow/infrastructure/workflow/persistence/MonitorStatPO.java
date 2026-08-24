package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 流程监控统计持久化对象 - 对应 fe_wf_monitor_stat 表
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@TableName("fe_wf_monitor_stat")
public class MonitorStatPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 统计日期 */
    private String statDate;

    /** 流程定义Key */
    private String procDefKey;

    /** 流程定义名称 */
    private String procDefName;

    /** 发起数量 */
    private Long startCount;

    /** 完成数量 */
    private Long completeCount;

    /** 进行中数量 */
    private Long runningCount;

    /** 驳回数量 */
    private Long rejectCount;

    /** 取消数量 */
    private Long cancelCount;

    /** 平均处理时长(分钟) */
    private Double avgDuration;

    /** 总处理时长(分钟) */
    private Long totalDuration;

    /** 处理数量 */
    private Long handleCount;

    /** 租户ID */
    private Long tenantId;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
