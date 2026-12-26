package org.flowengine.audit.domain.model.query;

import lombok.Data;

/**
 * 控制库分页查询条件。
 */
@Data
public class ControlQuery {

    private String keyword;

    private String controlType;

    private String controlMode;

    private String frequency;

    private String status;

    private Integer isKey;

    private String ownerName;

    private int pageNum = 1;

    private int pageSize = 20;
}