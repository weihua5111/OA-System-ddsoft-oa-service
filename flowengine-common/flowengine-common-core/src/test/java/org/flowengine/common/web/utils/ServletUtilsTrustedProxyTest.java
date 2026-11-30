package org.flowengine.common.web.utils;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 可信代理判定契约：默认只信环回，内网地址必须由运维显式配置。
 *
 * <p>纯内存用例，不依赖外部中间件，故同时标 dev 与 local；不标 Tag 会被根 pom 的
 * surefire {@code groups=local,dev} 过滤掉，表现为 “Tests run: 0” 静默通过。</p>
 */
@Tag("dev")
@Tag("local")
class ServletUtilsTrustedProxyTest {

    @SuppressWarnings("unchecked")
    private static Predicate<String> checker() {
        return (Predicate<String>) ReflectionTestUtils.getField(ServletUtils.class, "trustedProxyChecker");
    }

    @Test
    void siteLocalAddressIsNotTrustedByDefault() {
        Predicate<String> checker = checker();
        assertTrue(checker.test("127.0.0.1"));
        assertFalse(checker.test("192.168.1.10"));
        assertFalse(checker.test("10.0.0.5"));
    }

    @Test
    void cidrMatchUsesAddressBytes() {
        assertTrue((Boolean) ReflectionTestUtils.invokeMethod(ServletUtils.class, "isInNetwork",
                "10.12.3.4", "10.12.0.0/16"));
        assertFalse((Boolean) ReflectionTestUtils.invokeMethod(ServletUtils.class, "isInNetwork",
                "10.13.3.4", "10.12.0.0/16"));
        assertTrue((Boolean) ReflectionTestUtils.invokeMethod(ServletUtils.class, "isInNetwork",
                "10.12.3.4", "10.12.3.4"));
    }
}
