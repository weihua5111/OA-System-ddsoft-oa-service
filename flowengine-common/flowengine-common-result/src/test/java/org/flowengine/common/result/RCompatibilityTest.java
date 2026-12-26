package org.flowengine.common.result;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Tag;

/**
 * 迁移兼容回归：历史 R 的 JSON 形状与默认文案不得因为继承统一 R 而改变。
 */
@Tag("local")
class RCompatibilityTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void legacyOkKeepsSuccessTextAndJsonShape() throws Exception {
        R<String> response = R.ok("success", "payload");

        assertEquals(200, response.getCode());
        assertEquals("success", response.getMsg());
        assertEquals("payload", response.getData());
        assertInstanceOf(org.flowengine.common.core.domain.R.class, response);
        assertTrue(org.flowengine.common.core.domain.R.isSuccess(response));

        JsonNode json = objectMapper.readTree(objectMapper.writeValueAsString(response));
        assertEquals(200, json.get("code").asInt());
        assertEquals("success", json.get("msg").asText());
        assertEquals("payload", json.get("data").asText());
    }

    @Test
    void legacyOkStringKeepsMessageOverloadSemantics() {
        // 历史语义：R.ok(String) 命中消息重载，data 为 null；不能当成数据重载。
        R<String> response = R.ok("payload");

        assertEquals(200, response.getCode());
        assertEquals("payload", response.getMsg());
        assertNull(response.getData());
    }

    @Test
    void migratedCallSitesKeepLegacyEnvelope() throws Exception {
        // 迁移规则：legacy R.ok() -> core R.ok("success")，R.fail() -> core R.fail("operation failed")。
        org.flowengine.common.core.domain.R<Void> migratedOk =
            org.flowengine.common.core.domain.R.ok("success");
        org.flowengine.common.core.domain.R<Void> migratedFail =
            org.flowengine.common.core.domain.R.fail("operation failed");

        R<Void> legacyOk = R.ok();
        R<Void> legacyFail = R.fail();

        assertEquals(objectMapper.readTree(objectMapper.writeValueAsString(legacyOk)),
            objectMapper.readTree(objectMapper.writeValueAsString(migratedOk)));
        assertEquals(objectMapper.readTree(objectMapper.writeValueAsString(legacyFail)),
            objectMapper.readTree(objectMapper.writeValueAsString(migratedFail)));
    }

    @Test
    void legacyWarnKeepsLegacy301() {
        R<Void> response = R.warn("注意");

        assertEquals(301, response.getCode());
        assertEquals("注意", response.getMsg());
        assertNull(response.getData());
    }

    @Test
    void legacyFailKeepsOperationFailedText() {
        R<Void> response = R.fail();

        assertEquals(500, response.getCode());
        assertEquals("operation failed", response.getMsg());
    }

    @Test
    void fluentMethodsStillReturnLegacyType() {
        R<String> response = R.<String>ok().code(202).msg("已接受").data("done");

        assertInstanceOf(R.class, response);
        assertEquals(202, response.getCode());
        assertEquals("已接受", response.getMsg());
        assertEquals("done", response.getData());
    }

    @Test
    void resultAliasStillDelegatesToLegacyR() {
        Result<String> result = Result.<String>ok("ok");

        assertEquals(200, result.getCode());
        assertEquals("success", result.getMsg());
        assertEquals("ok", result.getData());
        assertTrue(result.isSuccess());
        assertInstanceOf(R.class, result.toR());
    }
}
