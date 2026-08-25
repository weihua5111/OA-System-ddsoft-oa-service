package org.flowengine.application.topology.dto;

import lombok.Data;

/**
 * 20260417-拓扑图查询请求DTO
 */
@Data
public class TopologyQueryDTO {

    /** 拓扑图名称 */
    private String topologyName;

    /** 拓扑图类型 */
    private String type;

    /** 状态 */
    private String status;

    /** 页码 */
    private Integer pageNo = 1;

    /** 每页大小 */
    private Integer pageSize = 10;

    /** 排序字段 */
    private String orderBy = "createTime";

    /** 排序方向 */
    private String sortDirection = "desc";
}
