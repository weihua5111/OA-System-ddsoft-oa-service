package org.flowengine.common.encrypt.utils;

import cn.hutool.core.codec.Base64;
import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.HexUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.Mode;
import cn.hutool.crypto.Padding;
import cn.hutool.crypto.SecureUtil;
import cn.hutool.crypto.SmUtil;
import cn.hutool.crypto.asymmetric.KeyType;
import cn.hutool.crypto.asymmetric.RSA;
import cn.hutool.crypto.asymmetric.SM2;
import cn.hutool.crypto.symmetric.SM4;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * 安全相关工具类
 *
 * @author 老马
 */
public class EncryptUtils {

    /**
     * 公钥
     */
    public static final String PUBLIC_KEY = "publicKey";

    /**
     * 私钥
     */
    public static final String PRIVATE_KEY = "privateKey";

    /** AES 显式工作模式：CBC + PKCS5 填充（不再依赖 JCE/hutool 默认的 ECB） */
    private static final String AES_CBC = "AES/CBC/PKCS5Padding";
    /** AES/SM4 分组长度 16 字节，IV 取 16 字节随机值 */
    private static final int IV_LENGTH = 16;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    /**
     * Base64加密
     *
     * @param data 待加密数据
     * @return 加密后字符串
     */
    public static String encryptByBase64(String data) {
        return Base64.encode(data, StandardCharsets.UTF_8);
    }

    /**
     * Base64解密
     *
     * @param data 待解密数据
     * @return 解密后字符串
     */
    public static String decryptByBase64(String data) {
        return Base64.decodeStr(data, StandardCharsets.UTF_8);
    }

    /**
     * AES加密（AES/CBC/PKCS5Padding，随机 IV）
     *
     * @param data     待加密数据
     * @param password 秘钥字符串
     * @return 加密后字符串, 采用Base64编码，格式 base64(iv(16) || 密文)
     */
    public static String encryptByAes(String data, String password) {
        return Base64.encode(aesCbc(data, password));
    }

    /**
     * AES加密（AES/CBC/PKCS5Padding，随机 IV）
     *
     * @param data     待加密数据
     * @param password 秘钥字符串
     * @return 加密后字符串, 采用Hex编码，格式 hex(iv(16) || 密文)
     */
    public static String encryptByAesHex(String data, String password) {
        return HexUtil.encodeHexStr(aesCbc(data, password));
    }

    /**
     * AES解密。先按新格式（iv(16) || 密文，CBC）解析；失败回落历史 ECB 格式，
     * 兼容前端会话 AES 密文，不因切换模式导致旧密文解不开。
     *
     * @param data     待解密数据
     * @param password 秘钥字符串
     * @return 解密后字符串
     */
    public static String decryptByAes(String data, String password) {
        validateAesKey(password);
        byte[] key = password.getBytes(StandardCharsets.UTF_8);
        try {
            // 兼容 HEX 编码密文 hex(iv(16) || CBC密文)，判定思路同 decodeSm4；非 HEX 维持原 Base64 路径
            String trimmed = data == null ? null : data.trim();
            boolean looksHex = StrUtil.isNotBlank(trimmed)
                && trimmed.length() % 2 == 0
                && trimmed.chars().allMatch(c -> Character.isDigit(c) || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F'));
            byte[] combined = looksHex ? HexUtil.decodeHex(trimmed) : Base64.decode(data);
            if (combined != null && combined.length > IV_LENGTH) {
                byte[] iv = Arrays.copyOf(combined, IV_LENGTH);
                byte[] body = Arrays.copyOfRange(combined, IV_LENGTH, combined.length);
                Cipher cipher = Cipher.getInstance(AES_CBC);
                cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new IvParameterSpec(iv));
                return new String(cipher.doFinal(body), StandardCharsets.UTF_8);
            }
        } catch (Exception ignored) {
            // 非新 CBC 格式，回落历史 ECB
        }
        return SecureUtil.aes(key).decryptStr(data, StandardCharsets.UTF_8);
    }

    /**
     * AES/CBC/PKCS5Padding 加密，返回 iv(16) || 密文。IV 每次 SecureRandom 随机，
     * 不再依赖 JCE/hutool 默认的 ECB（无 IV、相同明文得相同密文）。
     */
    private static byte[] aesCbc(String data, String password) {
        validateAesKey(password);
        byte[] iv = new byte[IV_LENGTH];
        SECURE_RANDOM.nextBytes(iv);
        try {
            Cipher cipher = Cipher.getInstance(AES_CBC);
            cipher.init(Cipher.ENCRYPT_MODE,
                new SecretKeySpec(password.getBytes(StandardCharsets.UTF_8), "AES"),
                new IvParameterSpec(iv));
            byte[] cipherText = cipher.doFinal(data.getBytes(StandardCharsets.UTF_8));
            byte[] combined = new byte[IV_LENGTH + cipherText.length];
            System.arraycopy(iv, 0, combined, 0, IV_LENGTH);
            System.arraycopy(cipherText, 0, combined, IV_LENGTH, cipherText.length);
            return combined;
        } catch (Exception e) {
            throw new IllegalStateException("AES加密失败", e);
        }
    }

    private static void validateAesKey(String password) {
        if (StrUtil.isBlank(password)) {
            throw new IllegalArgumentException("AES需要传入秘钥信息");
        }
        // aes算法的秘钥要求是16位、24位、32位
        int[] array = {16, 24, 32};
        if (!ArrayUtil.contains(array, password.length())) {
            throw new IllegalArgumentException("AES秘钥长度要求为16位、24位、32位");
        }
    }

    /**
     * SM4加密（SM4/CBC/PKCS5Padding，随机 IV，Base64编码）
     *
     * @param data     待加密数据
     * @param password 秘钥字符串
     * @return 加密后字符串, 采用Base64编码，格式 base64(iv(16) || 密文)
     */
    public static String encryptBySm4(String data, String password) {
        return Base64.encode(sm4Cbc(data, password));
    }

    /**
     * SM4加密（SM4/CBC/PKCS5Padding，随机 IV，Hex编码）
     *
     * @param data     待加密数据
     * @param password 秘钥字符串
     * @return 加密后字符串, 采用Hex编码，格式 hex(iv(16) || 密文)
     */
    public static String encryptBySm4Hex(String data, String password) {
        return HexUtil.encodeHexStr(sm4Cbc(data, password));
    }

    /**
     * sm4解密（SM4/CBC/PKCS5Padding，解析 iv(16) || 密文；兼容 Base64/Hex）
     *
     * @param data     待解密数据（可以是Base64或Hex编码）
     * @param password 秘钥字符串
     * @return 解密后字符串
     */
    public static String decryptBySm4(String data, String password) {
        validateSm4Key(password);
        byte[] combined = decodeSm4(data);
        byte[] iv = Arrays.copyOf(combined, IV_LENGTH);
        byte[] body = Arrays.copyOfRange(combined, IV_LENGTH, combined.length);
        SM4 sm4 = new SM4(Mode.CBC, Padding.PKCS5Padding,
            password.getBytes(StandardCharsets.UTF_8), iv);
        return sm4.decryptStr(body, StandardCharsets.UTF_8);
    }

    /**
     * SM4/CBC/PKCS5Padding 加密，返回 iv(16) || 密文。IV 每次 SecureRandom 随机，
     * 不再依赖默认 ECB（无 IV、相同明文得相同密文）。
     */
    private static byte[] sm4Cbc(String data, String password) {
        validateSm4Key(password);
        byte[] iv = new byte[IV_LENGTH];
        SECURE_RANDOM.nextBytes(iv);
        SM4 sm4 = new SM4(Mode.CBC, Padding.PKCS5Padding,
            password.getBytes(StandardCharsets.UTF_8), iv);
        byte[] cipherText = sm4.encrypt(data.getBytes(StandardCharsets.UTF_8));
        byte[] combined = new byte[IV_LENGTH + cipherText.length];
        System.arraycopy(iv, 0, combined, 0, IV_LENGTH);
        System.arraycopy(cipherText, 0, combined, IV_LENGTH, cipherText.length);
        return combined;
    }

    private static void validateSm4Key(String password) {
        if (StrUtil.isBlank(password)) {
            throw new IllegalArgumentException("SM4需要传入秘钥信息");
        }
        // sm4算法的秘钥要求是16位长度
        if (IV_LENGTH != password.length()) {
            throw new IllegalArgumentException("SM4秘钥长度要求为16位");
        }
    }

    /** 兼容 Base64 / Hex 两种编码解码 SM4 密文。 */
    private static byte[] decodeSm4(String data) {
        if (StrUtil.isBlank(data)) {
            return new byte[0];
        }
        String trimmed = data.trim();
        boolean looksHex = trimmed.length() % 2 == 0
            && trimmed.chars().allMatch(c -> Character.isDigit(c) || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F'));
        if (looksHex) {
            return HexUtil.decodeHex(trimmed);
        }
        return Base64.decode(trimmed);
    }

    /**
     * 产生sm2加解密需要的公钥和私钥
     *
     * @return 公私钥Map
     */
    public static Map<String, String> generateSm2Key() {
        Map<String, String> keyMap = new HashMap<>(2);
        SM2 sm2 = SmUtil.sm2();
        keyMap.put(PRIVATE_KEY, sm2.getPrivateKeyBase64());
        keyMap.put(PUBLIC_KEY, sm2.getPublicKeyBase64());
        return keyMap;
    }

    /**
     * sm2公钥加密
     *
     * @param data      待加密数据
     * @param publicKey 公钥
     * @return 加密后字符串, 采用Base64编码
     */
    public static String encryptBySm2(String data, String publicKey) {
        if (StrUtil.isBlank(publicKey)) {
            throw new IllegalArgumentException("SM2需要传入公钥进行加密");
        }
        SM2 sm2 = SmUtil.sm2(null, publicKey);
        return sm2.encryptBase64(data, StandardCharsets.UTF_8, KeyType.PublicKey);
    }

    /**
     * sm2公钥加密
     *
     * @param data      待加密数据
     * @param publicKey 公钥
     * @return 加密后字符串, 采用Hex编码
     */
    public static String encryptBySm2Hex(String data, String publicKey) {
        if (StrUtil.isBlank(publicKey)) {
            throw new IllegalArgumentException("SM2需要传入公钥进行加密");
        }
        SM2 sm2 = SmUtil.sm2(null, publicKey);
        return sm2.encryptHex(data, StandardCharsets.UTF_8, KeyType.PublicKey);
    }

    /**
     * sm2私钥解密
     *
     * @param data       待解密数据
     * @param privateKey 私钥
     * @return 解密后字符串
     */
    public static String decryptBySm2(String data, String privateKey) {
        if (StrUtil.isBlank(privateKey)) {
            throw new IllegalArgumentException("SM2需要传入私钥进行解密");
        }
        SM2 sm2 = SmUtil.sm2(privateKey, null);
        return sm2.decryptStr(data, KeyType.PrivateKey, StandardCharsets.UTF_8);
    }

    /**
     * 产生RSA加解密需要的公钥和私钥
     *
     * @return 公私钥Map
     */
    public static Map<String, String> generateRsaKey() {
        Map<String, String> keyMap = new HashMap<>(2);
        RSA rsa = SecureUtil.rsa();
        keyMap.put(PRIVATE_KEY, rsa.getPrivateKeyBase64());
        keyMap.put(PUBLIC_KEY, rsa.getPublicKeyBase64());
        return keyMap;
    }

    /**
     * rsa公钥加密
     *
     * @param data      待加密数据
     * @param publicKey 公钥
     * @return 加密后字符串, 采用Base64编码
     */
    public static String encryptByRsa(String data, String publicKey) {
        if (StrUtil.isBlank(publicKey)) {
            throw new IllegalArgumentException("RSA需要传入公钥进行加密");
        }
        RSA rsa = SecureUtil.rsa(null, publicKey);
        return rsa.encryptBase64(data, StandardCharsets.UTF_8, KeyType.PublicKey);
    }

    /**
     * rsa公钥加密
     *
     * @param data      待加密数据
     * @param publicKey 公钥
     * @return 加密后字符串, 采用Hex编码
     */
    public static String encryptByRsaHex(String data, String publicKey) {
        if (StrUtil.isBlank(publicKey)) {
            throw new IllegalArgumentException("RSA需要传入公钥进行加密");
        }
        RSA rsa = SecureUtil.rsa(null, publicKey);
        return rsa.encryptHex(data, StandardCharsets.UTF_8, KeyType.PublicKey);
    }

    /**
     * rsa私钥解密
     *
     * @param data       待解密数据
     * @param privateKey 私钥
     * @return 解密后字符串
     */
    public static String decryptByRsa(String data, String privateKey) {
        if (StrUtil.isBlank(privateKey)) {
            throw new IllegalArgumentException("RSA需要传入私钥进行解密");
        }
        RSA rsa = SecureUtil.rsa(privateKey, null);
        return rsa.decryptStr(data, KeyType.PrivateKey, StandardCharsets.UTF_8);
    }

    /**
     * md5加密
     *
     * @param data 待加密数据
     * @return 加密后字符串, 采用Hex编码
     */
    public static String encryptByMd5(String data) {
        return SecureUtil.md5(data);
    }

    /**
     * sha256加密
     *
     * @param data 待加密数据
     * @return 加密后字符串, 采用Hex编码
     */
    public static String encryptBySha256(String data) {
        return SecureUtil.sha256(data);
    }

    /**
     * sm3加密
     *
     * @param data 待加密数据
     * @return 加密后字符串, 采用Hex编码
     */
    public static String encryptBySm3(String data) {
        return SmUtil.sm3(data);
    }

}
