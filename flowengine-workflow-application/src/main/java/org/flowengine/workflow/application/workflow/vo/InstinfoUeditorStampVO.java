package org.flowengine.workflow.application.workflow.vo;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 文档编辑器印章VO - 用于Controller层返回
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class InstinfoUeditorStampVO {

    private Long id;
    private String stampId;
    private String editorId;
    private String instId;
    private String stepId;
    private String objectId;
    private String mainKeyId;
    private String stampName;
    private String stampPath;
    private Integer positionX;
    private Integer positionY;
    private Integer width;
    private Integer height;
    private String userId;
    private String userName;
    private LocalDateTime stampTime;
    private LocalDateTime createTime;
    private Integer delFlag;
}
