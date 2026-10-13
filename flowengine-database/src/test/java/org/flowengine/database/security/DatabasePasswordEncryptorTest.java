package org.flowengine.database.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link DatabasePasswordEncryptor} 契约测试（F6.4 加密密钥外置）。
 *
 * <p>开发时间：2026-10-13，作者：chenweihua</p>
 *
 * <p>核心验收：<b>生产环境缺密钥时启动失败</b>，而不是静默用代码内置的默认密钥。
 * 这条不能只靠「看代码觉得对」—— 必须实测构造器抛不抛异常。</p>
 */
@Tag("dev")
class DatabasePasswordEncryptorTest {

    @Test
    @DisplayName("🔴 生产环境缺密钥 ⇒ 启动失败（不使用代码内置默认密钥）")
    void missingKey_failsFast() {
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> new DatabasePasswordEncryptor("", false),
                "🔴 没有密钥且未显式允许降级时，必须启动失败");
        assertTrue(ex.getMessage().contains("DB_PASSWORD_KEY"),
                "错误信息应告诉运维怎么配: " + ex.getMessage());
    }

    @Test
    @DisplayName("🔴 null 密钥同样失败（@Value 缺省给的是空串，但显式 null 也要覆盖）")
    void nullKey_failsFast() {
        assertThrows(IllegalStateException.class,
                () -> new DatabasePasswordEncryptor(null, false));
    }

    @Test
    @DisplayName("🔴 空白密钥视为未配置")
    void blankKey_failsFast() {
        assertThrows(IllegalStateException.class,
                () -> new DatabasePasswordEncryptor("   ", false));
    }

    @Test
    @DisplayName("本地开发显式允许降级时可启动（打 WARN）")
    void allowDefaultKey_fallsBack() {
        assertDoesNotThrow(() -> new DatabasePasswordEncryptor("", true),
                "显式允许降级时应能启动，供本地开发使用");
    }

    @Test
    @DisplayName("配置了密钥时正常加解密，且不同密钥结果不同")
    void encryptDecrypt_roundTrip() {
        DatabasePasswordEncryptor enc = new DatabasePasswordEncryptor("MySecretKey@2026", false);
        String cipher = enc.encrypt("P@ssw0rd!");

        assertNotEquals("P@ssw0rd!", cipher, "🔴 密文不能等于明文");
        assertEquals("P@ssw0rd!", enc.decrypt(cipher), "解密必须还原成原文");

        DatabasePasswordEncryptor other = new DatabasePasswordEncryptor("DifferentKey@2026", false);
        assertNotEquals(cipher, other.encrypt("P@ssw0rd!"),
                "🔴 不同密钥必须产生不同密文，否则密钥形同虚设");
    }

    /**
     * 🔴 换密钥会让存量密文无法解密 —— 这是<b>必须让运维知道</b>的事实，不是缺陷。
     *
     * <p>20261013 实查：{@code sys_database_connection} 表当前有 0 行连接记录，
     * 所以升级到新密钥不存在「历史密文解不开」的实际风险。</p>
     *
     * <p>本用例把这个事实钉死：一旦将来<b>真的</b>有人在库里有存量数据，
     * 换密钥前必须先做数据迁移（用旧密钥解、用新密钥重写），
     * 否则所有数据库连接会同时不可用 —— 那是一次全站级故障。</p>
     */
    @Test
    @DisplayName("⚠️ 换密钥后旧密文解不开 —— 上线前必须确认无存量数据或先做迁移")
    void keyChange_breaksLegacyCiphertext() {
        DatabasePasswordEncryptor legacy = new DatabasePasswordEncryptor(
                DatabasePasswordEncryptor.LEGACY_DEFAULT_KEY, false);
        String cipherWithOldKey = legacy.encrypt("OldPassword123");

        DatabasePasswordEncryptor newKey = new DatabasePasswordEncryptor("NewSecretKey@2026", false);

        // 🔴 这是预期行为：解不开就是解不开，不能靠「猜」蒙混过关
        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> newKey.decrypt(cipherWithOldKey),
                "换密钥后旧密文应当解不开（若这里能解开，说明密钥没真正生效）");
        assertTrue(ex.getMessage().contains("解密失败"), ex.getMessage());

        // 但同一密钥下必须始终可解 —— 这才是「加解密正常」的判据
        assertEquals("OldPassword123", legacy.decrypt(cipherWithOldKey),
                "同一密钥必须能解开自己加密的数据");
    }

    @Test
    @DisplayName("空值与空串原样返回（不解密也不加密）")
    void blankValues_passThrough() {
        DatabasePasswordEncryptor enc = new DatabasePasswordEncryptor("MySecretKey@2026", false);
        assertEquals(null, enc.encrypt(null));
        assertEquals("", enc.encrypt(""));
        assertEquals(null, enc.decrypt(null));
        assertEquals("", enc.decrypt(""));
    }

    @Test
    @DisplayName("verify 正确识别密码匹配与否")
    void verify_works() {
        DatabasePasswordEncryptor enc = new DatabasePasswordEncryptor("MySecretKey@2026", false);
        String cipher = enc.encrypt("secret");
        assertTrue(enc.verify("secret", cipher));
        assertTrue(!enc.verify("wrong", cipher));
    }
}