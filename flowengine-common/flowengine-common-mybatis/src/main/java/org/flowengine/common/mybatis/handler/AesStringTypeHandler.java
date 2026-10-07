package org.flowengine.common.mybatis.handler;

import org.apache.ibatis.type.BaseTypeHandler;
import org.apache.ibatis.type.JdbcType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.sql.CallableStatement;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 敏感字符串列的透明加解密转换器（库内通用 AES-256-GCM）。
 *
 * <p><b>为什么不用项目已有的 {@code org.flowengine.common.encrypt} 拦截器</b>：
 * 那套基于 {@code @EncryptField} + {@code ParameterHandler#setParameters} 拦截，
 * 有三个问题不适合配置类敏感字段：
 * <ol>
 *   <li><b>只覆盖写库方向</b>。拦截的是 {@code setParameters}，读库不解密，
 *       所以「VO 不得回传原值」这条要求它帮不上忙；</li>
 *   <li><b>解密依赖同一份配置密码</b>。密码一旦轮换，历史密文全部解不开且无迁移路径，
 *       而支付渠道的商户号与证书路径是长期数据，会伴随系统整个生命周期；</li>
 *   <li><b>反射改实体字段</b>。拦截器直接 {@code field.set()} 改入参对象，
 *       调用方拿到的实体已被篡改，同一对象后续再入库就会被二次加密。</li>
 * </ol>
 *
 * <p><b>为什么用 GCM 而不是 CBC</b>：CBC 只保证机密性，同一明文加密两次得到不同密文
 * （IV 随机是对的），但攻击者能篡改密文让解密结果变成别的合法数据——支付场景下
 * 这意味着「商户号 A」可以被改成「商户号 B」。GCM 带认证标签，密文被改动会解密失败。
 *
 * <p><b>密文格式</b>：{@code base64(iv || ciphertext || tag)}。
 * IV 必须每次随机（SecureRandom），绝不能固定——固定的 IV 会让「相同明文得相同密文」，
 * 密文就成了商户号的确定性编码，可被字典比对还原。
 *
 * <p><b>解密失败的处理</b>：返回 {@code null} 并打告警，不抛异常。
 * 密钥未配置或密文损坏时抛异常会让整个列表接口 500，
 * 而配置的展示价值远高于单条敏感值——运维需要看到「这个渠道配了但解不开」，
 * 才能去修；一个 500 只会让人以为整个支付配置都坏了。
 *
 * <p><b>本 handler 刻意不加 {@code @MappedTypes}，也不注册进全局 typeHandlers</b>：
 * 一旦被全局注册，它会以 String 为键劫持全库所有 String 字段。
 * 只允许在敏感字段上用 {@code @TableField(typeHandler = AesStringTypeHandler.class)} 显式声明。
 */
public class AesStringTypeHandler extends BaseTypeHandler<String> {

    private static final Logger log = LoggerFactory.getLogger(AesStringTypeHandler.class);

    /** 未配置密钥的告警只发一次，避免批量写入时刷屏 */
    private static final AtomicBoolean WARNED = new AtomicBoolean(false);

    /** AES-256 */
    private static final String ALGORITHM = "AES";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";

    /** GCM 推荐 12 字节 IV；认证标签 128 位 */
    private static final int IV_LENGTH = 12;
    private static final int TAG_LENGTH_BITS = 128;

    /**
     * 配置项名。密钥本身不写死在这里，交由各应用按环境注入。
     *
     * <p>留空时本 handler 退化为「明文写入、读出原值」，此时打一次性告警。
     * 这不是静默失效——明文比加密更容易发现；而直接抛异常会让系统起不来。
     */
    public static final String SECRET_KEY_ENV = "RSV_PAY_CHANNEL_SECRET";

    @Override
    public void setNonNullParameter(PreparedStatement ps, int i, String parameter, JdbcType jdbcType)
            throws SQLException {
        String secret = secretKey();
        if (secret == null || secret.isBlank()) {
            // 未配密钥时明文入库，但必须留痕：否则配置漏了密钥会一直静默裸奔，
            // 等到真出金才发现库里的商户号是明文
            warnNoSecret();
            ps.setString(i, parameter);
            return;
        }
        try {
            ps.setString(i, encrypt(parameter, secret));
        } catch (Exception ex) {
            // 加密失败不能吞掉参数后写明文：那等于把「本来要加密的数据」直接落库，
            // 且日志里没有痕迹。这里必须让整条语句失败，让问题在事务里暴露
            throw new SQLException("敏感字段加密失败，已中止写入", ex);
        }
    }

    @Override
    public String getNullableResult(ResultSet rs, String columnName) throws SQLException {
        return decryptQuietly(rs.getString(columnName));
    }

    @Override
    public String getNullableResult(ResultSet rs, int columnIndex) throws SQLException {
        return decryptQuietly(rs.getString(columnIndex));
    }

    @Override
    public String getNullableResult(CallableStatement cs, int columnIndex) throws SQLException {
        return decryptQuietly(cs.getString(columnIndex));
    }

    /**
     * 解密，失败返回 null。
     *
     * <p>必须区分三种情形：<b>本就没配</b>、<b>配了但存的是历史明文</b>、<b>密文损坏或密钥变更</b>。
     * 中间那一种是上线切换密钥时必然遇到的：先上线（未配密钥，明文入库），
     * 后来补上密钥，同一批数据在库里还是明文。
     *
     * <p><b>明文必须原样返回而不能返回 null</b>：返回 null 会被上层的
     * 「编辑时为空则沿用原值」逻辑当成原值是空，改一次别的东西就把商户号写空，
     * 运维无感知地丢掉已配好的支付配置。
     */
    private String decryptQuietly(String value) {
        if (value == null || value.isEmpty()) {
            return value;
        }
        String secret = secretKey();
        if (secret == null || secret.isBlank()) {
            // 未配置密钥时库里的值本身就是明文（退化为明文写入的必然结果），原样返回
            return value;
        }
        // 合法密文一定是够长的 base64；长度都不够 12 字节 IV + 16 字节 tag 的，
        // 只可能是补配密钥之前写进去的明文
        if (!looksLikeCipherText(value)) {
            log.warn("敏感字段疑似明文存储（可能是补配密钥前写入的数据），按原值返回。"
                    + "该行会在下次保存时被加密；若不需要加密请确认密钥配置是否符合预期");
            return value;
        }
        try {
            return decrypt(value, secret);
        } catch (Exception ex) {
            log.warn("敏感字段解密失败，返回空值。请检查密钥是否变更（改动密钥会导致历史密文无法解密）");
            return null;
        }
    }

    /**
     * 判断值是否具备密文的外形。
     *
     * <p>只做形状判断不做真实性判断：GCM 认证标签的校验要解密才知道，
     * 而这里的目的只是在解密前分流出「明显不可能是密文」的那些值，
     * 避免把明文误判成损坏密文而丢配置。
     */
    private boolean looksLikeCipherText(String value) {
        if (value.length() < IV_LENGTH + TAG_LENGTH_BITS / 8) {
            return false;
        }
        try {
            byte[] decoded = Base64.getDecoder().decode(value);
            return decoded.length > IV_LENGTH;
        } catch (IllegalArgumentException ex) {
            // 含非 base64 字符，base64 编码的密文不可能出现
            return false;
        }
    }

    /**
     * 未配置密钥时告警一次。
     *
     * <p>用 AtomicBoolean 而不是每条都打：保存一个渠道会写 4 个敏感字段，
     * 批量导入时一条 SQL 打 4 条同样的告警，真正的信息会被淹没。
     */
    private void warnNoSecret() {
        if (WARNED.compareAndSet(false, true)) {
            log.warn("未配置环境变量 {}，敏感字段将以明文入库。请在部署配置中补上该变量。", SECRET_KEY_ENV);
        }
    }

    /**
     * AES-256-GCM 加密。
     *
     * @param plain 明文
     * @param key   密钥（长度决定 AES-128/192/256）
     * @return base64(iv || ciphertext || tag)
     */
    public static String encrypt(String plain, String key) throws Exception {
        byte[] iv = new byte[IV_LENGTH];
        // SecureRandom 而非 Random：后者是线性同余序列，同一 seed 会产出相同 IV，
        // 而 IV 重复会直接摧毁 GCM 的安全性
        new SecureRandom().nextBytes(iv);
        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(Cipher.ENCRYPT_MODE, keySpec(key), new GCMParameterSpec(TAG_LENGTH_BITS, iv));
        byte[] encrypted = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));

        byte[] combined = new byte[iv.length + encrypted.length];
        System.arraycopy(iv, 0, combined, 0, iv.length);
        System.arraycopy(encrypted, 0, combined, iv.length, encrypted.length);
        return Base64.getEncoder().encodeToString(combined);
    }

    /**
     * AES-256-GCM 解密。
     *
     * @param cipherText base64(iv || ciphertext || tag)
     * @param key        密钥
     * @return 明文
     */
    public static String decrypt(String cipherText, String key) throws Exception {
        byte[] combined = Base64.getDecoder().decode(cipherText);
        if (combined.length <= IV_LENGTH) {
            throw new IllegalArgumentException("密文长度不足，无法解析出 IV");
        }
        byte[] iv = new byte[IV_LENGTH];
        System.arraycopy(combined, 0, iv, 0, IV_LENGTH);
        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(Cipher.DECRYPT_MODE, keySpec(key), new GCMParameterSpec(TAG_LENGTH_BITS, iv));
        return new String(cipher.doFinal(combined, IV_LENGTH, combined.length - IV_LENGTH), StandardCharsets.UTF_8);
    }

    /**
     * 派生密钥规格。
     *
     * <p>长度不足 16 字节直接拒绝而不是「补零凑够」：补零会让不同长度不足的密码
     * 派生出同一把密钥（`"ab"` 与 `"ab\0\0…"` 等价），而这类密码本就该被拒。
     */
    private static SecretKeySpec keySpec(String key) {
        byte[] bytes = key.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 16) {
            throw new IllegalArgumentException("敏感字段密钥长度不足 16 字节，无法用于 AES 加密");
        }
        return new SecretKeySpec(bytes, ALGORITHM);
    }

    /**
     * 取密钥。子类可覆盖以接入配置中心；默认从环境变量取。
     *
     * <p>刻意不在此持有静态缓存：密钥轮换后静态缓存会继续用旧值，
     * 表现是新数据用新密钥、旧数据用旧密钥，两种都能加密却只有一半能解密。
     */
    protected String secretKey() {
        return System.getenv(SECRET_KEY_ENV);
    }
}