package org.flowengine.community.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 收藏作品章节创建 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "收藏作品章节创建DTO")
public class CollectedWorkChapterCreateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "章节名称不能为空")
    @Size(max = 100, message = "章节名称长度不能超过100")
    @Schema(description = "章节名称")
    private String chapterName;

    @Schema(description = "章节序号")
    private Integer chapterOrder;

    @Schema(description = "章节内容")
    private String content;

    @Schema(description = "父章节ID")
    private Long parentId;
}