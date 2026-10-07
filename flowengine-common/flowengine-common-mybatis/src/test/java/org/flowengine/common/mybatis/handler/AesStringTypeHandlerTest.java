package org.flowengine.common.mybatis.handler;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.Base64;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 敏感字段透明加解密测试
 * <p>
 * 回归点：支付渠道的商户号、证书路径一旦被抹成 NULL 就是不可逆的配置丢失，
 * 而「静默丢数据」不抛异常也不打异常栈，只能靠这里钉住。
 */
@Tag("dev")
class AesStringTypeHandlerTest {

    /** 32 字节，符合 AES-256 要求 */
    private static final String KEY = "0123456789abcdef0123456789abcdef";

    // ===== 往返 =====

    @Test
    @DisplayName("加解密往返还原原文")
    void roundTrip() throws Exception {
        String plain = "1900000109";
        assertEquals(plain, AesStringTypeHandler.decrypt(AesStringTypeHandler.encrypt(plain, KEY), KEY));
    }

    @Test
    @DisplayName("中文与特殊字符往返不乱码")
    void roundTripWithUnicode() throws Exception {
        String plain = "商户号-测试-中文/特殊#字符";
        assertEquals(plain, AesStringTypeHandler.decrypt(AesStringTypeHandler.encrypt(plain, KEY), KEY));
    }

    @Test
    @DisplayName("同一明文两次加密得到不同密文")
    void ivIsRandomPerCall() throws Exception {
        // 固定 IV 会让密文成为明文的确定性编码，可被字典比对还原
        String plain = "1900000109";
        assertNotEquals(AesStringTypeHandler.encrypt(plain, KEY), AesStringTypeHandler.encrypt(plain, KEY));
    }

    // ===== 认证与篡改 =====

    @Test
    @DisplayName("密文被篡改后解密失败")
    void tamperedCipherFails() throws Exception {
        // GCM 的核心价值：攻击者改不了密文。改了必须解密失败而不是解出别的值
        String cipherText = AesStringTypeHandler.encrypt("1900000109", KEY);
        byte[] raw = Base64.getDecoder().decode(cipherText);
        // 改 IV 之后一个字节：GCM 会在 tag 校验阶段失败
        raw[0] ^= 0x01;
        String tampered = Base64.getEncoder().encodeToString(raw);
        assertThrows(Exception.class, () -> AesStringTypeHandler.decrypt(tampered, KEY));
    }

    @Test
    @DisplayName("换密钥后旧密文解不开")
    void wrongKeyFails() throws Exception {
        String cipherText = AesStringTypeHandler.encrypt("1900000109", KEY);
        String otherKey = "fedcba9876543210fedcba9876543210";
        assertThrows(Exception.class, () -> AesStringTypeHandler.decrypt(cipherText, otherKey));
    }

    @Test
    @DisplayName("长度不足 16 字节的密钥直接被拒")
    void shortKeyRejected() {
        // 补零凑长度会让 "ab" 与 "ab\0\0…" 派生同一把密钥，这类密码本就该拒
        assertThrows(IllegalArgumentException.class, () -> AesStringTypeHandler.encrypt("x", "short"));
    }

    // ===== 明文与密文分流（本次修复的回归点）=====

    @Test
    @DisplayName("已配密钥时历史明文按原值返回而不是 null")
    void plainTextSurvivesAfterKeyConfigured() throws Exception {
        // 场景：先上线（未配密钥，明文入库），后补密钥，库里那批数据还是明文。
        // 若解密失败返回 null，上层「编辑时为空则沿用原值」会把它当成原值是空，
        // 改一次别的东西就把商户号写空——配置被无声抹掉
        AesStringTypeHandler handler = handlerWithKey(KEY);
        assertEquals("1900000109", invokeDecryptQuietly(handler, "1900000109"));
    }

    @Test
    @DisplayName("已配密钥时正常密文仍能解出")
    void cipherTextStillDecrypts() throws Exception {
        AesStringTypeHandler handler = handlerWithKey(KEY);
        String plain = "1900000109";
        assertEquals(plain, invokeDecryptQuietly(handler, AesStringTypeHandler.encrypt(plain, KEY)));
    }

    @Test
    @DisplayName("未配密钥时按明文原样返回")
    void plainTextPassThroughWithoutKey() throws Exception {
        AesStringTypeHandler handler = handlerWithKey(null);
        assertEquals("1900000109", invokeDecryptQuietly(handler, "1900000109"));
    }

    @Test
    @DisplayName("空值原样返回不解密")
    void emptyValuePassThrough() throws Exception {
        AesStringTypeHandler handler = handlerWithKey(KEY);
        assertEquals(null, invokeDecryptQuietly(handler, null));
        assertEquals("", invokeDecryptQuietly(handler, ""));
    }

    @Test
    @DisplayName("看起来是密文但密钥不对时返回 null")
    void cipherLookalikeWithWrongKeyReturnsNull() throws Exception {
        // 与「明文原样返回」区分：外形像密文却解不开，属于密钥变更/密文损坏，
        // 返回 null 让上层显示为「未配置」，并已打出告警
        AesStringTypeHandler handler = handlerWithKey("fedcba9876543210fedcba9876543210");
        String cipherText = AesStringTypeHandler.encrypt("1900000109", KEY);
        assertEquals(null, invokeDecryptQuietly(handler, cipherText));
    }

    @Test
    @DisplayName("未配密钥时加密走明文而不抛异常")
    void writeWithoutKeyFallsBackToPlain() throws Exception {
        // 抛异常会让系统起不来；明文比加密更容易被发现，
        // 关键是 setNonNullParameter 里那条一次性告警不能丢。
        // 这里用 JDK 动态代理当 PreparedStatement 桩，顺带验证写入的确实是明文原值
        AesStringTypeHandler handler = handlerWithKey(null);
        StringBuilder written = new StringBuilder();
        java.sql.PreparedStatement ps = (java.sql.PreparedStatement) java.lang.reflect.Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{java.sql.PreparedStatement.class},
                (proxy, method, args) -> {
                    if ("setString".equals(method.getName())) {
                        written.append(args[1]);
                    }
                    return null;
                });
        handler.setNonNullParameter(ps, 1, "1900000109", null);
        assertEquals("1900000109", written.toString());
    }

    @Test
    @DisplayName("已配密钥时写入的是密文而非明文")
    void writeWithKeyStoresCipherText() throws Exception {
        AesStringTypeHandler handler = handlerWithKey(KEY);
        StringBuilder written = new StringBuilder();
        java.sql.PreparedStatement ps = (java.sql.PreparedStatement) java.lang.reflect.Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{java.sql.PreparedStatement.class},
                (proxy, method, args) -> {
                    if ("setString".equals(method.getName())) {
                        written.append(args[1]);
                    }
                    return null;
                });
        handler.setNonNullParameter(ps, 1, "1900000109", null);
        String stored = written.toString();
        assertNotEquals("1900000109", stored);
        assertEquals("1900000109", AesStringTypeHandler.decrypt(stored, KEY));
    }

    @Test
    @DisplayName("handler 不得注册为全局类型处理器")
    void notRegisteredAsGlobalHandler() {
        // 一旦被全局注册，它会以 String 为键劫持全库所有 String 字段
        assertTrue(Set.of(AesStringTypeHandler.class.getAnnotations()).stream()
                .noneMatch(a -> a.annotationType().getSimpleName().equals("MappedTypes")));
    }

    @Test
    @DisplayName("secretKey 保持 protected 以便子类接入配置中心")
    void secretKeyIsProtected() throws NoSuchMethodException {
        //刻意不设为 private：子类要能覆盖它来对接配置中心，
        // 改成 private 就把这条接入路径堵死了
        assertTrue(java.lang.reflect.Modifier.isProtected(
                AesStringTypeHandler.class.getDeclaredMethod("secretKey").getModifiers()));
    }

    // ===== 测试替身 =====

    /**
     * 造一个密钥固定的 handler：密钥走环境变量在测试里不可控，
     * 而 secretKey 是 protected，覆写它既能固定密钥也能覆盖「未配密钥」分支。
     */
    private AesStringTypeHandler handlerWithKey(String key) {
        return new AesStringTypeHandler() {
            @Override
            protected String secretKey() {
                return key;
            }
        };
    }

    /**
     * 反射调私有的 decryptQuietly：它正是 getNullableResult 的实际内容，
     * 直接测它比造 ResultSet 桩更贴近真实路径。
     */
    private String invokeDecryptQuietly(AesStringTypeHandler handler, String value) throws Exception {
        Method method = AesStringTypeHandler.class.getDeclaredMethod("decryptQuietly", String.class);
        method.setAccessible(true);
        return (String) method.invoke(handler, value);
    }
}
