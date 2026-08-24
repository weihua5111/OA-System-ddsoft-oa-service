package org.flowengine.workflow.application.workflow.vo;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 紧急程度变更日志VO - 用于Controller层返回
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class UrgencyChangeLogVO {

    private Long id;
    private String logId;
    private String instId;
    private String procId;
    private String procKey;
    private String oldUrgency;
    private String oldUrgencyName;
    private String newUrgency;
    private String newUrgencyName;
    private String changeUserId;
    private String changeUserName;
    private String changeReason;
    private LocalDateTime changeTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
