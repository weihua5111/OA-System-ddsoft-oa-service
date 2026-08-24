package org.flowengine.community.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 文章创建DTO
 */
@Schema(description = "文章创建")
public class ArticleCreateDTO {

    /** 文章标题 */
    @NotBlank(message = "文章标题不能为空")
    @Size(min = 1, max = 200, message = "文章标题长度必须在1-200之间")
    @Schema(description = "文章标题")
    private String articleTitle;

    /** 文章内容 */
    @NotBlank(message = "文章内容不能为空")
    @Schema(description = "文章内容")
    private String articleContent;

    /** 模块ID */
    @Schema(description = "模块ID")
    private String moduleId;

    /** 栏目ID */
    @Schema(description = "栏目ID")
    private String columnId;

    /** 分类ID */
    @Schema(description = "分类ID")
    private String classId;

    /** 标签（逗号分隔） */
    @Schema(description = "标签")
    private String tag;

    public ArticleCreateDTO() {
    }

    public String getArticleTitle() {
        return articleTitle;
    }

    public void setArticleTitle(String articleTitle) {
        this.articleTitle = articleTitle;
    }

    public String getArticleContent() {
        return articleContent;
    }

    public void setArticleContent(String articleContent) {
        this.articleContent = articleContent;
    }

    public String getModuleId() {
        return moduleId;
    }

    public void setModuleId(String moduleId) {
        this.moduleId = moduleId;
    }

    public String getColumnId() {
        return columnId;
    }

    public void setColumnId(String columnId) {
        this.columnId = columnId;
    }

    public String getClassId() {
        return classId;
    }

    public void setClassId(String classId) {
        this.classId = classId;
    }

    public String getTag() {
        return tag;
    }

    public void setTag(String tag) {
        this.tag = tag;
    }
}
