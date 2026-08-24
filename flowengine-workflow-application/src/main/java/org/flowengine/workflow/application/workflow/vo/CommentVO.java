package org.flowengine.workflow.application.workflow.vo;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 评论VO - 用于Controller层返回
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class CommentVO {

    private Long id;
    private String commentId;
    private Long userId;
    private String pid;
    private Integer idx;
    private String instId;
    private String stepId;
    private String content;
    private String loginName;
    private String userName;
    private LocalDateTime postTime;
    private Integer delFlag;
    private String opinionType;
    private Integer score;
}
