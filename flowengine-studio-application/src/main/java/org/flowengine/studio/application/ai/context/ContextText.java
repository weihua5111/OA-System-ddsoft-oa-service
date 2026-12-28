package org.flowengine.studio.application.ai.context;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 上下文装配公共文本工具：确定性裁剪、紧凑化、关键词分词、SHA-256 与数值格式化。
 * 20261227-chenweihua STUDIO-AI-13 WP1
 */
public final class ContextText {

    private static final Pattern ASCII_WORD = Pattern.compile("[a-z0-9][a-z0-9_-]{1,}");
    private static final Pattern CJK_RUN = Pattern.compile("[\\u4e00-\\u9fff]+");
    private static final int MAX_TOKENS = 32;

    private ContextText() {
    }

    /** 去换行/回车并 trim（保证 prompt 片段为稳定单行语义）。 */
    public static String compact(String value) {
        if (value == null) {
            return "";
        }
        return value.replace('\r', ' ').replace('\n', ' ').trim();
    }

    /** 确定性裁剪：超长时保留 maxChars-1 个字符并追加省略号，结果长度永不超过 maxChars。 */
    public static String clip(String value, int maxChars) {
        if (value == null) {
            return "";
        }
        if (maxChars <= 0) {
            return "";
        }
        if (value.length() <= maxChars) {
            return value;
        }
        if (maxChars == 1) {
            return "…";
        }
        return value.substring(0, maxChars - 1) + "…";
    }

    /**
     * 确定性关键词分词（小写）：ASCII 词（长度≥2）+ 中文连续串（长度 1 保留，长度≥2 拆 2-gram 并保留 ≤8 字的整串）。
     * 结果按出现顺序去重，最多 {@link #MAX_TOKENS} 个，避免检索开销无界。
     */
    public static Set<String> tokenize(String query) {
        Set<String> tokens = new LinkedHashSet<>();
        if (query == null) {
            return tokens;
        }
        String lower = query.toLowerCase(Locale.ROOT).trim();
        if (lower.isEmpty()) {
            return tokens;
        }
        Matcher ascii = ASCII_WORD.matcher(lower);
        while (ascii.find() && tokens.size() < MAX_TOKENS) {
            tokens.add(ascii.group());
        }
        Matcher cjk = CJK_RUN.matcher(lower);
        while (cjk.find() && tokens.size() < MAX_TOKENS) {
            String run = cjk.group();
            if (run.length() == 1) {
                tokens.add(run);
                continue;
            }
            for (int i = 0; i + 2 <= run.length() && tokens.size() < MAX_TOKENS; i++) {
                tokens.add(run.substring(i, i + 2));
            }
            if (run.length() <= 8 && tokens.size() < MAX_TOKENS) {
                tokens.add(run);
            }
        }
        if (tokens.isEmpty()) {
            tokens.add(lower);
        }
        return tokens;
    }

    /** UTF-8 字节的 SHA-256 十六进制（小写）。 */
    public static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest((value == null ? "" : value).getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                hex.append(Character.forDigit((b >> 4) & 0xF, 16)).append(Character.forDigit(b & 0xF, 16));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("JVM 不支持 SHA-256", e);
        }
    }

    /** 成本金额统一保留 6 位小数，避免浮点尾差影响确定性输出。 */
    public static double round6(double value) {
        if (!Double.isFinite(value)) {
            return 0.0d;
        }
        return Math.round(value * 1_000_000d) / 1_000_000d;
    }

    /** 数字紧凑输出：整数输出去掉 .0，其它保留最多 2 位小数。 */
    public static String formatNumber(double value) {
        if (!Double.isFinite(value)) {
            return "0";
        }
        if (value == Math.rint(value) && Math.abs(value) < 1_000_000_000d) {
            return String.valueOf((long) value);
        }
        String text = String.format(Locale.ROOT, "%.2f", value);
        while (text.endsWith("0")) {
            text = text.substring(0, text.length() - 1);
        }
        if (text.endsWith(".")) {
            text = text.substring(0, text.length() - 1);
        }
        return text;
    }
}
