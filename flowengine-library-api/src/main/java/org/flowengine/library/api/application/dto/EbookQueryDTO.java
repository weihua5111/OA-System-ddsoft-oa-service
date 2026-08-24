package org.flowengine.library.api.application.dto;

import lombok.Data;
import jakarta.validation.constraints.NotNull;
import java.io.Serializable;

/**
 * 电子书查询DTO
 */
@Data
public class EbookQueryDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 电子书名称 */
    private String name;

    /** 电子书编码 */
    private String code;

    /** 分类ID */
    private String categoryId;

    /** 作者 */
    private String author;

    /** 状态 */
    private Integer status;

    /** 标签 */
    private String tags;

    /** 页码 */
    private Integer pageNo = 1;

    /** 每页大小 */
    private Integer pageSize = 10;
}
