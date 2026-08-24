package org.flowengine.application.form.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.io.Serializable;

/**
 * 20260328-陈伟华-表单设计分类保存 DTO
 *
 * @author 陈伟华
 */
@Schema(description = "表单设计分类保存")
public class FormDesignGroupSaveDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "分类ID（更新时传入）")
    private String id;

    @Schema(description = "分类名称")
    private String name;

    @Schema(description = "排序号")
    private Integer sortNo;

    @Schema(description = "父级ID")
    private String parentId;

    public FormDesignGroupSaveDTO() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public Integer getSortNo() { return sortNo; }
    public void setSortNo(Integer sortNo) { this.sortNo = sortNo; }

    public String getParentId() { return parentId; }
    public void setParentId(String parentId) { this.parentId = parentId; }
}