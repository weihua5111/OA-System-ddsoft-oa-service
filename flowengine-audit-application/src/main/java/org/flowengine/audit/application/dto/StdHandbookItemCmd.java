package org.flowengine.audit.application.dto;

import java.util.List;

/**
 * 手册条目新增 / 修改入参。
 */
public record StdHandbookItemCmd(
        String handbookId,
        String bizNodeId,
        String level1Biz,
        String level2Biz,
        String bizItemName,
        String policyRuleText,
        String icGuidelineText,
        String complianceText,
        String riskCategoryText,
        String hiddenPartText,
        String requirementText,
        Integer keyControlFlag,
        List<StdHandbookItemRelCmd> rels
) {
}
