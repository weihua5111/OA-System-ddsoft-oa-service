package org.flowengine.database.service.impl;

import org.flowengine.database.config.DynamicDataSourceRegistry;
import org.flowengine.database.security.DatabasePasswordEncryptor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Tag;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

/**
 * 测试新建连接的目标校验：默认不把端点用作内网探测。
 */
@Tag("local")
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
        // 用公网 IP 字面量而不是域名：validateTestTarget 会做 DNS 解析，解析失败按 fail-closed 拒绝。
        // 早先这里写的是 db.example.com——该域名并不存在（NXDOMAIN），断言必然失败；
        // 只因本类此前没有 @Tag、被 surefire 的 <groups> 整类过滤掉，才一直表现为 “Tests run: 0 + BUILD SUCCESS”。
        assertDoesNotThrow(() -> validate(service(false),
                "jdbc:postgresql://8.8.8.8:5432/oa"));
    }

    @Test
    void unresolvableHostRejectedFailClosed() {
        // 解析不了的主机一律拒绝：解析失败时无法判断它是否指向内网，按 fail-closed 处理，防止内网探测。
        // 用 RFC 2606 保留的 .invalid 顶级域，保证任何环境下都解析不出来（不依赖具体 DNS 行为）。
        assertThrows(IllegalArgumentException.class, () -> validate(service(false),
                "jdbc:postgresql://db.invalid:5432/oa"));
        assertThrows(IllegalArgumentException.class, () -> validate(service(true),
                "jdbc:postgresql://db.invalid:5432/oa"));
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
