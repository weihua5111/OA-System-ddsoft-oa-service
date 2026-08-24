package org.flowengine.library.api.application.dto;

import lombok.Data;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.io.Serializable;

/**
 * 知识库分类创建DTO
 */
@Data
public class CategoryCreateDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 分类ID（更新时使用） */
    private String id;

    /** 创建者（更新时传入） */
    private String createBy;

    /** 分类名称 */
    @NotBlank(message = "分类名称不能为空")
    private String name;

    /** 分类编码 */
    @NotBlank(message = "分类编码不能为空")
    private String code;

    /** 父级ID */
    private String parentId;

    /** 排序 */
    private Integer sort = 0;

    /** 类型(1-知识库 2-电子书) */
    @NotNull(message = "分类类型不能为空")
    private Integer type;

    /** 状态(0-禁用 1-启用) */
    private Integer status = 1;

    /** 备注 */
    private String remarks;
}
