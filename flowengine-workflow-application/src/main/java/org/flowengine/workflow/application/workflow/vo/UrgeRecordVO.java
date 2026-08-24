package org.flowengine.workflow.application.workflow.vo;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 催办记录VO - 用于Controller层返回
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class UrgeRecordVO {

    private Long id;
    private String urgeId;
    private String instId;
    private String procId;
    private String procKey;
    private String urgeUserId;
    private String urgeUserName;
    private String targetUserId;
    private String targetUserName;
    private String message;
    private Integer urgeType;
    private LocalDateTime urgeTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
