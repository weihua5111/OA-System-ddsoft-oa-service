package org.flowengine.workflow.application.workflow.vo;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 临时会签人VO - 用于Controller层返回
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class TempSignUserVO {

    private Long id;
    private String tempSignUserId;
    private String instId;
    private String procKey;
    private String stepId;
    private String stepName;
    private String userId;
    private String userName;
    private String taskId;
    private String parentTaskId;
    private String addUserId;
    private String addUserName;
    private LocalDateTime addTime;
    private Integer dealStatus;
    private LocalDateTime dealTime;
    private String dealOpinion;
    private Integer approvalResult;
    private Integer validStatus;
    private Integer affectFlow;
    private String remark;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
