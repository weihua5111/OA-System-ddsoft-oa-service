package org.flowengine.community.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 创建/编辑章节 DTO
 */
@Schema(description = "创建/编辑章节")
public class CollectedWorkChapterCreateDTO {

    @Schema(description = "章节ID")
    private Long id;

    @NotNull(message = "作品ID不能为空")
    @Schema(description = "作品ID")
    private Long workId;

    @NotBlank(message = "章节标题不能为空")
    @Size(max = 200, message = "章节标题不能超过200字")
    @Schema(description = "章节标题")
    private String title;

    @NotBlank(message = "章节内容不能为空")
    @Schema(description = "章节内容")
    private String content;

    @Schema(description = "排序")
    private Integer sortOrder;

    /** 是否免费：0付费 1免费 */
    @Schema(description = "是否免费")
    private String isFree;

    /** 状态：published/draft */
    @Schema(description = "状态")
    private String status;

    public CollectedWorkChapterCreateDTO() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getWorkId() {
        return workId;
    }

    public void setWorkId(Long workId) {
        this.workId = workId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public Integer getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(Integer sortOrder) {
        this.sortOrder = sortOrder;
    }

    public String getIsFree() {
        return isFree;
    }

    public void setIsFree(String isFree) {
        this.isFree = isFree;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
