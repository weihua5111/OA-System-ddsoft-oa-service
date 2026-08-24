package org.flowengine.admin.web.library.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 知识库更新DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "知识库更新DTO")
public class LibraryUpdateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "知识库ID")
    @NotNull(message = "知识库ID不能为空")
    private Long id;

    @Schema(description = "知识库名称")
    @Size(max = 100, message = "知识库名称长度不能超过100个字符")
    private String libraryName;

    @Schema(description = "知识库描述")
    @Size(max = 500, message = "知识库描述长度不能超过500个字符")
    private String description;

    @Schema(description = "封面图片")
    private String coverImage;

    @Schema(description = "分类")
    @Size(max = 50, message = "分类长度不能超过50个字符")
    private String category;

    @Schema(description = "标签列表")
    private List<String> tags;

    @Schema(description = "知识库简介")
    @Size(max = 1000, message = "简介长度不能超过1000个字符")
    private String summary;

    @Schema(description = "允许外链")
    private String allowExternal;

    @Schema(description = "访问权限：public-公开，private-私有，internal-内部")
    private String accessLevel;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "备注")
    private String remark;
}
