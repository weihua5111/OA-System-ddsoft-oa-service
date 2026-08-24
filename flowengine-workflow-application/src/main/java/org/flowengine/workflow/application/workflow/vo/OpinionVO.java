package org.flowengine.workflow.application.workflow.vo;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 审批意见VO - 用于Controller层返回
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class OpinionVO {

    private Long id;
    private String opinionId;
    private String instId;
    private String stepId;
    private String content;
    private String opinionType;
    private String userId;
    private String loginName;
    private String userName;
    private String department;
    private LocalDateTime startTime;
    private LocalDateTime postTime;
    private LocalDateTime createTime;
    private String progress;
    private Integer efficiency;
    private Integer forceStatus;
    private Integer approvalResult;
    private Integer delFlag;
    private String attachmentUrl;
    /**
     * 20260720-新增：意见附件 JSON 数组字符串。
     * 与 OpinionPO.attachments 对齐，前端可直接解析展示附件列表。
     */
    private String attachments;
    private Integer score;
    private String scoreUserId;
    private LocalDateTime scoreTime;
}
