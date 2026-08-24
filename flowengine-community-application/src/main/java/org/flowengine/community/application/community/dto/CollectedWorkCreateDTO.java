package org.flowengine.community.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * 创建/编辑作品 DTO
 */
@Schema(description = "创建/编辑作品")
public class CollectedWorkCreateDTO {

    @Schema(description = "作品ID")
    private Long id;

    @NotBlank(message = "作品标题不能为空")
    @Size(max = 200, message = "标题不能超过200字")
    @Schema(description = "作品标题")
    private String title;

    @Schema(description = "封面图")
    private String coverImage;

    @Size(max = 1000, message = "简介不能超过1000字")
    @Schema(description = "简介")
    private String description;

    @Schema(description = "分类")
    private String category;

    @Schema(description = "标签列表")
    private List<String> tags;

    /** 状态：published/draft */
    @Schema(description = "状态")
    private String status;

    /** 是否公开：0私密 1公开 */
    @Schema(description = "是否公开")
    private String isPublic;

    public CollectedWorkCreateDTO() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getCoverImage() {
        return coverImage;
    }

    public void setCoverImage(String coverImage) {
        this.coverImage = coverImage;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public List<String> getTags() {
        return tags;
    }

    public void setTags(List<String> tags) {
        this.tags = tags;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getIsPublic() {
        return isPublic;
    }

    public void setIsPublic(String isPublic) {
        this.isPublic = isPublic;
    }
}
