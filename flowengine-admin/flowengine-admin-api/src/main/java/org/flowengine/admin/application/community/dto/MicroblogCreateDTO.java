package org.flowengine.admin.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 微博创建DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "微博创建DTO")
public class MicroblogCreateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "微博内容")
    @NotBlank(message = "微博内容不能为空")
    @Size(max = 2000, message = "微博内容长度不能超过2000个字符")
    private String content;

    @Schema(description = "图片URL列表")
    private List<String> images;

    @Schema(description = "视频URL")
    private String videoUrl;

    @Schema(description = "发布位置")
    private String location;

    @Schema(description = "转发微博ID")
    private Long forwardId;

    @Schema(description = "转发原文内容")
    private String originalContent;
}
