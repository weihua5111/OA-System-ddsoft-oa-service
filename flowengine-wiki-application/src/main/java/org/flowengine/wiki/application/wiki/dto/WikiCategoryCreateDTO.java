package org.flowengine.wiki.application.wiki.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 创建分类DTO
 */
@Data
public class WikiCategoryCreateDTO {

    /** 分类名称 */
    @NotBlank(message = "分类名称不能为空")
    @Size(max = 50, message = "分类名称不能超过50字符")
    private String categoryName;

    /** 分类编码 */
    @NotBlank(message = "分类编码不能为空")
    @Size(max = 50, message = "分类编码不能超过50字符")
    private String categoryCode;

    /** 分类图标 */
    private String icon;

    /** 父级ID */
    private Long parentId;

    /** 排序 */
    private Integer sort = 0;

    /** 分类描述 */
    private String description;
}
