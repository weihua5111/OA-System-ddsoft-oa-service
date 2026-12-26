package org.flowengine.audit.domain.model.query;

import lombok.Data;

/**
 * 手册条目分页查询条件：领域节点（含子孙）/ 关键词 / 层级 / 状态。
 */
@Data
public class StdHandbookItemQuery {

    private String handbookId;

    private String bizNodeId;

    /** 是否连带子孙领域节点下的条目 */
    private boolean includeChildren = true;

    private String keyword;

    private String status;

    private int pageNum = 1;

    private int pageSize = 20;
}
