package org.flowengine.community.application.oa.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 任务附件DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@lombok.Data
public final class OaTaskAttachmentDTO {

    /** 附件ID */
    private String id;

    /** 任务ID */
    @NotBlank(message = "任务ID不能为空")
    private String taskId;

    /** 文件名 */
    @NotBlank(message = "文件名不能为空")
    @Size(max = 200, message = "文件名长度不能超过200")
    private String fileName;

    /** 文件路径 */
    @NotBlank(message = "文件路径不能为空")
    private String filePath;

    /** 文件大小(字节) */
    private Long fileSize;

    /** 文件类型(MIME) */
    private String fileType;

    /** 文件扩展名 */
    private String fileExt;

    /** 附件类型: normal/image/video/file */
    private String attachType;

    /** 缩略图URL */
    private String thumbnailUrl;

    /** 排序 */
    private Integer sort;
}
