package org.flowengine.workflow.application.workflow.vo;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 文档编辑器印章条件VO - 用于Controller层返回
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class StepsettingUeditorVO {

    private Long id;
    private String settingId;
    private String procId;
    private String stepId;
    private String formEditorId;
    private String editorConfig;
    private String conditions;
    private String description;
    private Integer status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
