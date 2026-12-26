package org.flowengine.audit.application.dto;

import lombok.Data;
import org.flowengine.audit.domain.model.entity.StdHandbookItemRel;

import java.util.ArrayList;
import java.util.List;

/**
 * 手册条目详情（全字段 + 外部关联清单）。
 */
@Data
public class StdHandbookItemDetail {

    private String id;

    private String handbookId;

    private String serialNo;

    private String bizNodeId;

    private String bizNodeName;

    private String bizPath;

    private String level1Biz;

    private String level2Biz;

    private String bizItemName;

    private String policyRuleText;

    private String icGuidelineText;

    private String complianceText;

    private String riskCategoryText;

    private String hiddenPartText;

    private String requirementText;

    private Integer keyControlFlag;

    private String sourceType;

    private String status;

    private String snapshotHash;

    private Integer sort;

    private List<StdHandbookItemRel> rels = new ArrayList<>();
}
