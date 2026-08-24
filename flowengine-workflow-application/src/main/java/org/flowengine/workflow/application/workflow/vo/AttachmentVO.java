package org.flowengine.workflow.application.workflow.vo;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 附件VO - 用于Controller层返回
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class AttachmentVO {

    private Long id;
    private String attachmentId;
    private String instId;
    private String procId;
    private String stepId;
    private String fileName;
    private String fileUrl;
    private Long fileSize;
    private String fileType;
    private String loginName;
    private String userName;
    private LocalDateTime uploadTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
