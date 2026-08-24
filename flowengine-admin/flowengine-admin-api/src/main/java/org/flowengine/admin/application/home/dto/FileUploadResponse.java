package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 文件上传响应DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "文件上传响应DTO")
public class FileUploadResponse implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "文件ID")
    private String id;

    @Schema(description = "文件名称")
    private String fileName;

    @Schema(description = "文件URL")
    private String fileUrl;
}
