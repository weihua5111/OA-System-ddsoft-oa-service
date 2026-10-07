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
 * 受约人待办任务。
 * 20261007-chenweihua：订单是「申请人的视角」，任务是「受约人的视角」。
 * 二者不同步——一单可能先后产生「待接单」「待服务」「待填结果」三个任务，
 * 受约人工作台只认本表，不去反推订单状态，避免两边口径打架。
 *
 * <p>due_time 即 SLA 截止，定时任务按它扫超时并催办。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_order_task")
public class FeRsvOrderTask implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long orderId;

    /** confirm 待确认 / service 待服务 / result 待录结果 */
    private String taskType;

    private Long assigneeId;
    private String assigneeName;

    /** pending 待处理 / done 已处理 / transferred 已转派 / timeout 超时 */
    private String status;

    private LocalDateTime dueTime;
    private LocalDateTime handleTime;
    private String handleResult;
    private String opinion;

    /** 催办次数，防止无限催办骚扰受约人 */
    private Integer urgeCount;

    private String delFlag;
    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
