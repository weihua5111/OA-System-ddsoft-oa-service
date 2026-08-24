package org.flowengine.library.api.application.dto;

import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 知识库分类详情DTO
 */
@Data
public class CategoryDetailDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键ID */
    private String id;

    /** 分类名称 */
    private String name;

    /** 分类编码 */
    private String code;

    /** 父级ID */
    private String parentId;

    /** 父级名称 */
    private String parentName;

    /** 排序 */
    private Integer sort;

    /** 类型(1-知识库 2-电子书) */
    private Integer type;

    /** 状态(0-禁用 1-启用) */
    private Integer status;

    /** 备注 */
    private String remarks;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
