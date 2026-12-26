package org.flowengine.audit.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * RCM 明细行：一条「风险 → 控制 → 测试程序」的对应关系。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class RcmItem extends AuditEntity {

    private String rcmId;

    private String riskId;

    private String riskCode;

    private String riskName;

    private String controlId;

    private String controlCode;

    private String controlName;

    private String controlObjective;

    private String controlActivity;

    private String frequency;

    private Integer keyControl;

    private String testProcedure;

    private String testMethod;

    private String ownerDept;

    private String ownerPost;

    private String systemName;

    private Integer walkthroughRequired;

    private Integer sort;
}