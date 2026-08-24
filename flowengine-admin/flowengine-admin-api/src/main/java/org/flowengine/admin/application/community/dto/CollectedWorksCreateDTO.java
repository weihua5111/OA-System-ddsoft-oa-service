package org.flowengine.admin.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 作品集创建DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "作品集创建DTO")
public class CollectedWorksCreateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "作品集标题")
    @NotBlank(message = "作品集标题不能为空")
    @Size(max = 100, message = "作品集标题长度不能超过100个字符")
    private String title;

    @Schema(description = "封面图片")
    private String coverImage;

    @Schema(description = "作品集描述")
    @Size(max = 500, message = "作品集描述长度不能超过500个字符")
    private String description;

    @Schema(description = "分类")
    private String category;

    @Schema(description = "标签列表")
    private List<String> tags;

    @Schema(description = "是否公开:0-私有,1-公开")
    private String isPublic = "1";
}
