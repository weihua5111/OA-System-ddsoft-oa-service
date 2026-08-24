package org.flowengine.community.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 收藏作品创建 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "收藏作品创建DTO")
public class CollectedWorkCreateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "作品名称不能为空")
    @Size(max = 100, message = "作品名称长度不能超过100")
    @Schema(description = "作品名称")
    private String name;

    @Schema(description = "作品描述")
    private String description;

    @Schema(description = "作品类型")
    private String workType;

    @Schema(description = "作品封面")
    private String coverUrl;

    @Schema(description = "作品内容/文件URL")
    private String contentUrl;

    @Schema(description = "作者名称")
    private String authorName;

    @Schema(description = "标签，多个用逗号分隔")
    private String tags;
}