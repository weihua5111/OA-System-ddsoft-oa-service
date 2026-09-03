package org.flowengine.system.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 模板分类 VO
 *
 * @author flowengine
 */
@Data
public class SysDesignTemplateCategoryVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 分类ID/名称（使用名称作为ID，便于前端select组件使用）
     */
    private String id;

    /**
     * 分类名称
     */
    private String categoryName;

    public SysDesignTemplateCategoryVo(String categoryName) {
        this.id = categoryName;
        this.categoryName = categoryName;
    }
}
