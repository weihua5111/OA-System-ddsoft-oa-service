package org.flowengine.workflow.application.workflow.vo;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 流程抄送记录VO - 用于Controller层返回
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class InstCCVO {

    private Long id;
    private String ccId;
    private String instId;
    private String procId;
    private String stepId;
    private String ccUserId;
    private String ccUserName;
    private String opinion;
    private Integer isRead;
    private LocalDateTime readTime;
    private LocalDateTime ccTime;
    private LocalDateTime createTime;
    private Integer delFlag;
}
