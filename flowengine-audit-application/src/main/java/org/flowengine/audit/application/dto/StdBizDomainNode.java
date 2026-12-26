package org.flowengine.audit.application.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 业务领域树节点（含条目统计与子节点）。
 */
@Data
public class StdBizDomainNode {

    private String id;

    private String code;

    private String name;

    private String parentId;

    private String path;

    private Integer level;

    private Integer sort;

    private String status;

    private String remark;

    private String domainOwnerId;

    private String domainOwnerName;

    private long itemCount;

    private long handbookCount;

    private List<StdBizDomainNode> children = new ArrayList<>();
}
