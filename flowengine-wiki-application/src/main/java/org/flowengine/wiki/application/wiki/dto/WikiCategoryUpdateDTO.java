package org.flowengine.wiki.application.wiki.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 更新分类DTO
 */
@Data
public class WikiCategoryUpdateDTO {

    /** 分类ID */
    @NotNull(message = "分类ID不能为空")
    private Long id;

    /** 分类名称 */
    @Size(max = 50, message = "分类名称不能超过50字符")
    private String categoryName;

    /** 分类图标 */
    private String icon;

    /** 排序 */
    private Integer sort;

    /** 分类描述 */
    private String description;

    /** 状态 */
    private String status;
}
