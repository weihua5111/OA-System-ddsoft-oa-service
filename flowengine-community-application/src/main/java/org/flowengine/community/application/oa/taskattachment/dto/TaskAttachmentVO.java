package org.flowengine.community.application.oa.taskattachment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 任务附件 VO
 */
@Data
@Schema(description = "任务附件")
public class TaskAttachmentVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "附件ID")
    private Long id;

    @Schema(description = "任务ID")
    private Long taskId;

    @Schema(description = "文件名称")
    private String fileName;

    @Schema(description = "文件路径")
    private String fileUrl;

    @Schema(description = "文件大小")
    private Long fileSize;

    @Schema(description = "文件类型")
    private String fileType;

    @Schema(description = "上传人ID")
    private String uploadUserId;

    @Schema(description = "上传人名称")
    private String uploadUserName;

    @Schema(description = "上传时间")
    private LocalDateTime uploadTime;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;
}