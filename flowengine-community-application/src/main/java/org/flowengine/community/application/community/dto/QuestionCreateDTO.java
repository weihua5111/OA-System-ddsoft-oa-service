package org.flowengine.community.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 问答发布DTO
 */
@Schema(description = "问答发布")
public class QuestionCreateDTO {

    /** 问题标题 */
    @NotBlank(message = "问题标题不能为空")
    @Size(min = 1, max = 200, message = "问题标题长度必须在1-200之间")
    @Schema(description = "问题标题")
    private String title;

    /** 问题内容 */
    @NotBlank(message = "问题内容不能为空")
    @Schema(description = "问题内容")
    private String content;

    /** 标签 */
    @Schema(description = "标签")
    private String tag;

    /** 栏目ID */
    @Schema(description = "栏目ID")
    private String columnId;

    /** 分类ID */
    @Schema(description = "分类ID")
    private String classId;

    /** 可见范围：1所有人 2指定人 3创建人 */
    @Schema(description = "可见范围")
    private String accessFlag;

    public QuestionCreateDTO() {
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

    public String getTag() {
        return tag;
    }

    public void setTag(String tag) {
        this.tag = tag;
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

    public String getAccessFlag() {
        return accessFlag;
    }

    public void setAccessFlag(String accessFlag) {
        this.accessFlag = accessFlag;
    }
}
