package org.flowengine.admin.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 作品集项创建DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "作品集项创建DTO")
public class CollectedWorksItemCreateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "作品集ID")
    private Long worksId;

    @Schema(description = "作品集项标题")
    @NotBlank(message = "作品集项标题不能为空")
    @Size(max = 100, message = "作品集项标题长度不能超过100个字符")
    private String title;

    @Schema(description = "作品集项内容")
    private String content;

    @Schema(description = "作品集项封面")
    private String coverImage;

    @Schema(description = "作品集项描述")
    @Size(max = 500, message = "作品集项描述长度不能超过500个字符")
    private String description;

    @Schema(description = "排序序号")
    private Integer sortOrder;

    @Schema(description = "是否免费:0-收费,1-免费")
    private String isFree = "1";
}
