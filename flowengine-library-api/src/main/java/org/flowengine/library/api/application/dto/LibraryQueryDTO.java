package org.flowengine.library.api.application.dto;

import lombok.Data;
import jakarta.validation.constraints.NotNull;
import java.io.Serializable;
import java.util.List;

/**
 * 知识库查询DTO
 */
@Data
public class LibraryQueryDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 知识库名称 */
    private String name;

    /** 知识库编码 */
    private String code;

    /** 分类ID */
    private String categoryId;

    /** 状态 */
    private Integer status;

    /** 权限类型 */
    private Integer permissionType;

    /** 标签 */
    private String tags;

    /** 页码 */
    private Integer pageNo = 1;

    /** 每页大小 */
    private Integer pageSize = 10;
}
