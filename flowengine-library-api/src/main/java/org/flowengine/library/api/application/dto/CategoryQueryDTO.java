package org.flowengine.library.api.application.dto;

import lombok.Data;
import java.io.Serializable;

/**
 * 知识库分类查询DTO
 */
@Data
public class CategoryQueryDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 分类名称 */
    private String name;

    /** 分类编码 */
    private String code;

    /** 父级ID */
    private String parentId;

    /** 类型(1-知识库 2-电子书) */
    private Integer type;

    /** 状态 */
    private Integer status;

    /** 页码 */
    private Integer pageNo = 1;

    /** 每页大小 */
    private Integer pageSize = 10;
}
