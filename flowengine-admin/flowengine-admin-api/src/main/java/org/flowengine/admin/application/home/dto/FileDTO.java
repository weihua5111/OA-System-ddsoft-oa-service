package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 文件信息DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "文件信息DTO")
public class FileDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "文件ID")
    private String id;

    @Schema(description = "文件名称")
    private String fileName;

    @Schema(description = "文件大小(字节)")
    private Long fileSize;

    @Schema(description = "文件大小文本")
    private String fileSizeText;

    @Schema(description = "文件类型")
    private String fileType;

    @Schema(description = "文件图标")
    private String icon;

    @Schema(description = "分享人")
    private String shareUser;

    @Schema(description = "分享时间")
    private String shareTime;

    @Schema(description = "下载次数")
    private Integer downloadCount;
}
