package org.flowengine.workflow.application.workflow.vo;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 文档编辑器审阅记录VO - 用于Controller层返回
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class InstinfoUeditorLogVO {

    private Long id;
    private String logId;
    private String editorId;
    private String instId;
    private String userId;
    private String userName;
    private String actionType;
    private String description;
    private LocalDateTime actionTime;
    private LocalDateTime createTime;
    private Integer delFlag;
}
