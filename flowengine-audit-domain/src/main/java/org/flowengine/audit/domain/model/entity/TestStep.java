package org.flowengine.audit.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 控制测试步骤：测试程序、预期结果、实际结果与结论。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class TestStep extends AuditEntity {

    private String testId;

    private Integer stepNo;

    private String procedure;

    private String expectedResult;

    private String actualResult;

    private String result;

    private String remark;
}
