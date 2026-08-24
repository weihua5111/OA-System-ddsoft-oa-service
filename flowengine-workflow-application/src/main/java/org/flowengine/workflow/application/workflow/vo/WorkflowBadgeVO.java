package org.flowengine.workflow.application.workflow.vo;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 角标VO - 用于Controller层返回
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class WorkflowBadgeVO {

    private Long id;
    private Long userId;
    private String userName;
    private String procId;
    private String procKey;
    private String procName;
    private Integer todoCount;
    private Integer doneCount;
    private Integer ccCount;
    private Integer totalBadge;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
