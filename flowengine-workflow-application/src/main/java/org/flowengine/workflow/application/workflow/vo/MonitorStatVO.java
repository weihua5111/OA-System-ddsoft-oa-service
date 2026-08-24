package org.flowengine.workflow.application.workflow.vo;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 流程监控统计VO - 用于Controller层返回
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class MonitorStatVO {

    private Long id;
    private String statDate;
    private String procDefKey;
    private String procDefName;
    private Long startCount;
    private Long completeCount;
    private Long runningCount;
    private Long rejectCount;
    private Long cancelCount;
    private Double avgDuration;
    private Long totalDuration;
    private Long handleCount;
    private Long tenantId;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
