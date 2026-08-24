package org.flowengine.workflow.application.workflow.vo;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 共享步骤配置VO - 用于Controller层返回
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class ShareStepConfigVO {

    private Long id;
    private String userId;
    private String userName;
    private String procId;
    private String procName;
    private String stepKey;
    private String stepName;
    private String configData;
    private String configName;
    private Integer shareType;
    private Integer status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
