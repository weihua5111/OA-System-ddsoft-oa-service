package org.flowengine.reservation.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 流转轨迹（审计）。
 * 20261007-chenweihua：只追加、永不修改。任何状态变更必须落一条，
 * 包括定时任务（爽约/过号/过期）与管理员代操作——operator_role 区分来源，
 * 否则后台统计「人工处理量」会把系统自动流转算进去，指标失真。
 *
 * <p>本表是订单详情页时间轴的唯一数据源，也是「这单到底谁拖了」的仲裁依据。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_order_trace")
public class FeRsvOrderTrace implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long orderId;

    /** 步骤号，异常流转沿用当前步骤号 */
    private Integer stepNo;

    /** 动作码，见 OrderActionEnum */
    private String action;

    private String fromStatus;
    private String toStatus;

    private Long operatorId;
    private String operatorName;

    /** applicant/provider/dispatcher/admin/system，见 OperatorRoleEnum */
    private String operatorRole;

    private String reason;

    /** 附加信息 JSON（如派单命中链路、改约前后值） */
    private String extra;

    private String ipAddr;

    /**
     * 轨迹发生时间。
     * 20261007-chenweihua：P0 建表时遗漏，由 20261007_reservation_p3_runtime_fix.sql 补上。
     * 详情页时间轴与审计都需要它；靠雪花 ID 反推时间属于把实现细节当业务字段用，不做。
     */
    private LocalDateTime createTime;
}
