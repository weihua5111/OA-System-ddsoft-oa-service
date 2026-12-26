package org.flowengine.audit.domain.rule;

import org.flowengine.audit.domain.model.entity.Rcm;
import org.flowengine.audit.domain.model.entity.RcmItem;
import org.flowengine.audit.domain.model.stat.RcmCoverage;
import org.flowengine.audit.domain.model.stat.RiskBrief;
import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("local")
class RcmRuleTest {

    private Rcm rcm(String status) {
        Rcm r = new Rcm();
        r.setId("rcm-1");
        r.setStatus(status);
        return r;
    }

    private RcmItem item(String riskId, String controlId, String procedure) {
        RcmItem i = new RcmItem();
        i.setRiskId(riskId);
        i.setRiskCode("RSK-" + riskId);
        i.setControlId(controlId);
        i.setTestProcedure(procedure);
        return i;
    }

    @Test
    void emptyItemsCannotPublish() {
        ServiceException e = assertThrows(ServiceException.class, () -> RcmRule.assertPublishable(rcm("DRAFT"), List.of()));
        assertEquals(422, e.getCode());
    }

    @Test
    void itemWithoutControlOrProcedureCannotPublish() {
        assertEquals(422, assertThrows(ServiceException.class,
                () -> RcmRule.assertPublishable(rcm("DRAFT"), List.of(item("r1", null, "抽样检查")))).getCode());
        assertEquals(422, assertThrows(ServiceException.class,
                () -> RcmRule.assertPublishable(rcm("DRAFT"), List.of(item("r1", "c1", " ")))).getCode());
    }

    @Test
    void duplicateRiskControlPairRejected() {
        List<RcmItem> items = List.of(item("r1", "c1", "抽查"), item("r1", "c1", "抽查"));
        assertEquals(409, assertThrows(ServiceException.class, () -> RcmRule.assertPublishable(rcm("DRAFT"), items)).getCode());
    }

    @Test
    void archivedRcmCannotPublishAgain() {
        assertEquals(409, assertThrows(ServiceException.class,
                () -> RcmRule.assertPublishable(rcm("ARCHIVED"), List.of(item("r1", "c1", "抽查")))).getCode());
        assertDoesNotThrow(() -> RcmRule.assertPublishable(rcm("DRAFT"), List.of(item("r1", "c1", "抽查"))));
    }

    @Test
    void coverageCountsRisksAndKeyRisks() {
        List<RiskBrief> risks = new ArrayList<>();
        risks.add(brief("r1", 1));
        risks.add(brief("r2", 1));
        risks.add(brief("r3", 0));
        risks.add(brief("r4", 0));
        List<RcmItem> items = List.of(item("r1", "c1", "抽查"), item("r2", "c2", "复核"), item("r3", "c3", "比对"), item("r3", "c4", "复核"));
        RcmCoverage cov = RcmRule.coverage("rcm-1", risks, items);
        assertEquals(4, cov.getTotalRisks());
        assertEquals(3, cov.getCoveredRisks());
        assertEquals(2, cov.getKeyRisks());
        assertEquals(2, cov.getKeyCovered());
        assertEquals(75.0, cov.getCoverageRate());
        assertEquals(100.0, cov.getKeyCoverageRate());
        assertEquals(1, cov.getDuplicatedRisks());
        assertEquals(1, cov.getUncovered().size());
        assertEquals("r4", cov.getUncovered().get(0).getId());
        assertTrue(cov.getItemCount() == 4);
    }

    @Test
    void coverageOfEmptyScopeIsFull() {
        RcmCoverage cov = RcmRule.coverage("rcm-1", List.of(), List.of());
        assertEquals(100.0, cov.getCoverageRate());
        assertEquals(100.0, cov.getKeyCoverageRate());
    }

    private RiskBrief brief(String id, int key) {
        RiskBrief b = new RiskBrief();
        b.setId(id);
        b.setCode("RSK-" + id);
        b.setName("风险" + id);
        b.setIsKey(key);
        return b;
    }
}