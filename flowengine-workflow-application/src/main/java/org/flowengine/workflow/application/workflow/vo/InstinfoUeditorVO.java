package org.flowengine.workflow.application.workflow.vo;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 文档编辑器VO - 用于Controller层返回
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class InstinfoUeditorVO {

    private Long id;
    private String editorId;
    private String instId;
    private String objectId;
    private String mainKeyId;
    private String stepId;
    private String content;
    private Integer version;
    private String userId;
    private String userName;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
