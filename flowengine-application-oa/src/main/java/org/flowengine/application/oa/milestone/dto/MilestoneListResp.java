package org.flowengine.application.oa.milestone.dto;

import lombok.Data;
import java.io.Serializable;
import java.util.List;

/**
 * 里程碑列表响应DTO
 */
@Data
public class MilestoneListResp implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 页码 */
    private Integer pageNo;

    /** 每页条数 */
    private Integer pageSize;

    /** 总记录数 */
    private Long total;

    /** 里程碑列表 */
    private List<MilestoneItemDTO> list;
}
