package org.flowengine.workflow.application.workflow.vo;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 流程定义VO - 用于Controller层返回
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class ProcessDefinitionVO {

    private Long id;
    private String procId;
    private String procKey;
    private String procName;
    private String description;
    private Integer version;
    private String category;
    private Long cateid;
    private String formId;
    private String formName;
    private String tableName;
    private Integer status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
