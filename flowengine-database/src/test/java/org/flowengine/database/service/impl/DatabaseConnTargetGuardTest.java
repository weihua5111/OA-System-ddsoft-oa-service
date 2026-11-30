package org.flowengine.database.service.impl;

import org.flowengine.database.config.DynamicDataSourceRegistry;
import org.flowengine.database.security.DatabasePasswordEncryptor;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

/**
 * 测试新建连接的目标校验：默认不把端点用作内网探测。
 */
class DatabaseConnTargetGuardTest {

    private static DatabaseConnServiceImpl service(boolean allowInternalHost) {
        DatabaseConnServiceImpl service = new DatabaseConnServiceImpl(
                mock(DatabasePasswordEncryptor.class), mock(DynamicDataSourceRegistry.class));
        ReflectionTestUtils.setField(service, "allowInternalHost", allowInternalHost);
        return service;
    }

    private static void validate(DatabaseConnServiceImpl service, String url) {
        ReflectionTestUtils.invokeMethod(service, "validateTestTarget", url);
    }

    @Test
    void publicHostAllowed() {
        assertDoesNotThrow(() -> validate(service(false),
                "jdbc:postgresql://db.example.com:5432/oa"));
    }

    @Test
    void internalHostRejectedByDefault() {
        assertThrows(IllegalArgumentException.class, () -> validate(service(false),
                "jdbc:mysql://127.0.0.1:3306/oa"));
        assertThrows(IllegalArgumentException.class, () -> validate(service(false),
                "jdbc:postgresql://10.0.0.5:5432/oa"));
        assertThrows(IllegalArgumentException.class, () -> validate(service(false),
                "jdbc:sqlserver://192.168.1.9;DatabaseName=oa"));
    }

    @Test
    void internalHostAllowedAfterExplicitOptIn() {
        assertDoesNotThrow(() -> validate(service(true), "jdbc:mysql://127.0.0.1:3306/oa"));
    }

    @Test
    void malformedOrMultiHostUrlRejected() {
        assertThrows(IllegalArgumentException.class, () -> validate(service(true), "not-a-jdbc-url"));
        assertThrows(IllegalArgumentException.class, () -> validate(service(true),
                "jdbc:mysql://db1.example.com,db2.example.com:3306/oa"));
    }
}
