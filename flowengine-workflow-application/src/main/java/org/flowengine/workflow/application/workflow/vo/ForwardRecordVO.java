package org.flowengine.workflow.application.workflow.vo;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 转发记录VO - 用于Controller层返回
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class ForwardRecordVO {

    private Long id;
    private String forwardRecordId;
    private String instId;
    private String procKey;
    private String stepId;
    private String stepName;
    private String taskId;
    private String fromUserId;
    private String fromUserName;
    private String fromDeptName;
    private String toUserId;
    private String toUserName;
    private String toDeptName;
    private String forwardUserId;
    private String forwardUserName;
    private LocalDateTime forwardTime;
    private String forwardOpinion;
    private Integer forwardStatus;
    private LocalDateTime handleTime;
    private String handleResult;
    private Integer keepOriginalPermission;
    private Integer originalCanHandle;
    private String newTaskId;
    private Integer forwardLevel;
    private String parentForwardId;
    private String variablesSnapshot;
    private Integer notifyStatus;
    private String remark;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
