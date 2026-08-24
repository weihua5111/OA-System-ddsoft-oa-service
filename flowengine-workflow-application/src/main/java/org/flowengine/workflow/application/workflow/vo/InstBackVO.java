package org.flowengine.workflow.application.workflow.vo;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 流程退回记录VO - 用于Controller层返回
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class InstBackVO {

    private Long id;
    private String backId;
    private String instId;
    private String procId;
    private String stepId;
    private String fromStepId;
    private String toStepId;
    private String backUserId;
    private String backUserName;
    private String opinion;
    private LocalDateTime backTime;
    private LocalDateTime createTime;
    private Integer delFlag;
}
