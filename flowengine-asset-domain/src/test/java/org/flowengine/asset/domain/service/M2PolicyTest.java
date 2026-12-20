package org.flowengine.asset.domain.service;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Tag("dev")
class M2PolicyTest {

    @Test
    void billStateMachineAllowsOnlyDeclaredTransitions() {
        assertEquals(BillPolicy.APPROVING, BillPolicy.assertTransition(BillPolicy.DRAFT, BillPolicy.APPROVING));
        assertEquals(BillPolicy.APPROVED, BillPolicy.assertTransition(BillPolicy.APPROVING, BillPolicy.APPROVED));
        assertEquals(BillPolicy.EFFECTIVE, BillPolicy.assertTransition(BillPolicy.APPROVED, BillPolicy.EFFECTIVE));
        assertEquals(BillPolicy.REVERSED, BillPolicy.assertTransition(BillPolicy.EFFECTIVE, BillPolicy.REVERSED));
        assertEquals(BillPolicy.CANCELLED, BillPolicy.assertTransition(BillPolicy.DRAFT, BillPolicy.CANCELLED));
        assertThrows(ServiceException.class, () -> BillPolicy.assertTransition(BillPolicy.DRAFT, BillPolicy.EFFECTIVE));
        assertThrows(ServiceException.class, () -> BillPolicy.assertTransition(BillPolicy.CANCELLED, BillPolicy.DRAFT));
    }

    @Test
    void stockInPostIsSingleDirectionAndAmountUsesBigDecimal() {
        StockInPolicy.assertPostable(StockInPolicy.DRAFT);
        assertThrows(ServiceException.class, () -> StockInPolicy.assertPostable(StockInPolicy.POSTED));
        assertEquals(3, StockInPolicy.assertQuantity(3));
        assertThrows(ServiceException.class, () -> StockInPolicy.assertQuantity(0));
        assertEquals(new BigDecimal("30.00"),
                StockInPolicy.amount(2, new BigDecimal("15.00")).setScale(2));
    }

    @Test
    void bomVersionIsIncrementalAndOnlyDraftCanBeChanged() {
        assertEquals(2, BomPolicy.nextRevisionNo(1));
        assertEquals(3, BomPolicy.nextRevisionNo(2));
        BomPolicy.assertEditable(BomPolicy.DRAFT);
        BomPolicy.assertPublishable(BomPolicy.DRAFT);
        assertThrows(ServiceException.class, () -> BomPolicy.assertEditable(BomPolicy.PUBLISHED));
        assertThrows(ServiceException.class, () -> BomPolicy.assertPublishable(BomPolicy.OBSOLETE));
    }

    @Test
    void maintPlanValidatesTriggerAndSeparatesBasis() {
        MaintPlanPolicy.assertTrigger("CALENDAR");
        MaintPlanPolicy.assertBasis("REGULATION");
        assertThrows(ServiceException.class, () -> MaintPlanPolicy.assertTrigger("YEARLY"));
        assertThrows(ServiceException.class, () -> MaintPlanPolicy.assertBasis("30"));
        MaintPlanPolicy.assertInterval(30, "DAY", "CALENDAR");
        assertThrows(ServiceException.class, () -> MaintPlanPolicy.assertInterval(0, "DAY", "CALENDAR"));
        assertEquals(LocalDate.of(2026, 1, 31),
                MaintPlanPolicy.nextDue(LocalDate.of(2026, 1, 1), 30, "DAY", "CALENDAR"));
        assertNull(MaintPlanPolicy.nextDue(LocalDate.of(2026, 1, 1), 2, "TIMES", "METER"));
    }
}
