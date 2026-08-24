package org.flowengine.workflow.application.workflow.vo;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 流程定义VO - 用于Controller层返回
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class ProcDefVO {

    private Long id;
    private String procDefId;
    private String procDefKey;
    private String procDefName;
    private Integer version;
    private String category;
    private String description;
    private String diagramResource;
    private String xmlResource;
    private Integer deploymentId;
    private String deploymentTime;
    private Integer isLatest;
    private Integer isSuspended;
    private Integer status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
