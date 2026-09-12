package org.flowengine.infrastructure.im.config;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import static org.junit.jupiter.api.Assertions.*;

@Tag("dev")
@Tag("local")
class ImRequireTokenPolicyTest {

    @Test
    void requireTokenTrueIsNoOp() {
        assertDoesNotThrow(() ->
                ImRequireTokenPolicy.assertSafeOrWarn(true, "websocket", "prod",
                        LoggerFactory.getLogger(ImRequireTokenPolicyTest.class)));
    }

    @Test
    void requireTokenFalseInProdThrows() {
        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                ImRequireTokenPolicy.assertSafeOrWarn(false, "websocket", "prod",
                        LoggerFactory.getLogger(ImRequireTokenPolicyTest.class)));
        assertTrue(ex.getMessage().contains("require-token=false"));
    }

    @Test
    void requireTokenFalseInDevOnlyWarns() {
        assertDoesNotThrow(() ->
                ImRequireTokenPolicy.assertSafeOrWarn(false, "webtransport", "dev",
                        LoggerFactory.getLogger(ImRequireTokenPolicyTest.class)));
    }

    @Test
    void isProdProfileDetectsProductionAlias() {
        assertTrue(ImRequireTokenPolicy.isProdProfile("production"));
        assertTrue(ImRequireTokenPolicy.isProdProfile("dev,prod"));
        assertFalse(ImRequireTokenPolicy.isProdProfile("dev,test"));
        assertFalse(ImRequireTokenPolicy.isProdProfile(null));
    }
}
