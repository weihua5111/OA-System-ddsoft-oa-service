package org.flowengine.asset.domain.service;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("dev")
class AssetGuardPolicyTest {

    @Test
    void criticalFieldsAreRejectedEvenInCamelCase() {
        assertThrows(ServiceException.class,
                () -> AssetEditPolicy.assertNoCriticalField(Set.of("assetName", "originalValue")));
        assertThrows(ServiceException.class,
                () -> AssetEditPolicy.assertNoCriticalField(Set.of("categoryId")));
        AssetEditPolicy.assertNoCriticalField(Set.of("assetName", "remark", "meterValue"));
    }

    @Test
    void batchSizeIsBounded() {
        assertThrows(ServiceException.class, () -> AssetEditPolicy.assertBatchSize(0));
        assertThrows(ServiceException.class, () -> AssetEditPolicy.assertBatchSize(1001));
        AssetEditPolicy.assertBatchSize(1000);
    }

    @Test
    void labelReasonAndPayloadAreValidated() {
        assertThrows(ServiceException.class, () -> LabelPolicy.assertReason("OTHER"));
        assertEquals("FIRST_PRINT", LabelPolicy.assertReason("FIRST_PRINT"));
        assertEquals("https://oa.example.com/a/ZC-001",
                LabelPolicy.qrPayload("https://oa.example.com/", "ZC-001"));
        assertFalse(LabelPolicy.qrPayload("", "ZC-001").contains("金额"));
    }

    @Test
    void auditDiffRedactsSensitiveValuesButKeepsChangeMarker() {
        String changes = AuditDiff.diff(
                Map.of("assetName", "旧", "originalValue", "100.00"),
                Map.of("assetName", "新", "originalValue", "200.00"),
                Set.of("originalValue"));
        assertTrue(changes.contains("\"field\":\"assetName\""));
        assertTrue(changes.contains("***"));
        assertFalse(changes.contains("200.00"));
    }
}
