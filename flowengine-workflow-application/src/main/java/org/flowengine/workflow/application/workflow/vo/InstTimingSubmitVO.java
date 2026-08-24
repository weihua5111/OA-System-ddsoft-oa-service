package org.flowengine.workflow.application.workflow.vo;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 定时提交VO - 用于Controller层返回
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class InstTimingSubmitVO {

    private Long id;
    private String instId;
    private String procId;
    private String procKey;
    private String stepId;
    private String stepName;
    private String targetUserId;
    private String targetUserName;
    private LocalDateTime submitTime;
    private Integer submitType;
    private Integer status;
    private String reason;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
