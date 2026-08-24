package org.flowengine.library.api.application.dto;

import lombok.Data;
import java.io.Serializable;
import java.util.List;

/**
 * 文档列表响应DTO
 */
@Data
public class DocumentListResp implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 当前页码 */
    private Integer pageNo;

    /** 每页大小 */
    private Integer pageSize;

    /** 总记录数 */
    private Long total;

    /** 数据列表 */
    private List<DocumentDetailDTO> list;
}
