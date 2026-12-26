package org.flowengine.audit.domain.model.query;

import lombok.Data;

/**
 * 控制测试计划分页查询条件。
 */
@Data
public class ControlTestQuery {

    private String keyword;

    private String controlId;

    private String testType;

    private String conclusion;

    private String status;

    private Integer isKeyControl;

    private int pageNum = 1;

    private int pageSize = 20;
}
