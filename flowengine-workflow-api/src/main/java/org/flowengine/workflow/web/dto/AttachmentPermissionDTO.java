package org.flowengine.workflow.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.io.Serializable;

/**
 * 附件权限数据传输对象
 */
@Data
@Schema(name = "AttachmentPermissionDTO", description = "附件权限数据传输对象")
public class AttachmentPermissionDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "附件ID")
    private Long attachmentId;

    @Schema(description = "是否可以下载")
    private Boolean canDownload;

    @Schema(description = "是否可以删除")
    private Boolean canDelete;

    @Schema(description = "是否可以预览")
    private Boolean canPreview;

    @Schema(description = "创建人ID")
    private Long createUserId;

    @Schema(description = "当前用户ID")
    private Long currentUserId;

    @Schema(description = "是否为创建人")
    private Boolean isCreator;
}
