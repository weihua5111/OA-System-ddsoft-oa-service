package org.flowengine.workflow.application.workflow.vo;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 流程意见VO - 用于Controller层返回（旧接口兼容）
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class ProcOpinionVO {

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
    private Integer delFlag;
    private Integer score;
}
