package org.flowengine.audit.domain.rule;

import org.flowengine.audit.domain.model.entity.StdHandbookItem;
import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Tag("local")
class HandbookPublishRuleTest {

    private StdHandbookItem item(String requirement, String risk) {
        StdHandbookItem item = new StdHandbookItem();
        item.setRequirementText(requirement);
        item.setRiskCategoryText(risk);
        return item;
    }

    @Test
    void completeItemIsPublishable() {
        assertTrue(HandbookPublishRule.isPublishable(item("内控合规要求正文", "【议事决策程序违规风险】")));
    }

    @Test
    void missingRequirementReported() {
        List<String> reasons = HandbookPublishRule.missingReasons(item("", "【风险】描述"));
        assertTrue(reasons.contains(HandbookPublishRule.MISSING_REQUIREMENT));
        assertFalse(reasons.contains(HandbookPublishRule.MISSING_RISK));
    }

    @Test
    void missingRiskReported() {
        List<String> reasons = HandbookPublishRule.missingReasons(item("内控合规要求正文", ""));
        assertTrue(reasons.contains(HandbookPublishRule.MISSING_RISK));
        assertFalse(reasons.contains(HandbookPublishRule.MISSING_REQUIREMENT));
    }

    @Test
    void publishedItemImmutable() {
        ServiceException e = assertThrows(ServiceException.class,
                () -> HandbookPublishRule.assertEditable("PUBLISHED"));
        assertEquals(409, e.getCode());
    }

    @Test
    void draftAndObsoleteEditable() {
        assertDoesNotThrow(() -> HandbookPublishRule.assertEditable("DRAFT"));
        assertDoesNotThrow(() -> HandbookPublishRule.assertEditable("OBSOLETE"));
    }
}
