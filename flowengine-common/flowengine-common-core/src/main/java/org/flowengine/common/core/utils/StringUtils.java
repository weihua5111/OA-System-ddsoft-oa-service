package org.flowengine.common.core.utils;

import cn.hutool.core.convert.Convert;
import cn.hutool.core.util.StrUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 字符串工具类
 * 委托给 Apache Commons Lang3 StringUtils
 *
 * @author 陈伟华
 */
public class StringUtils {

    public static final String SEPARATOR = ",";

    public static final String COMMA = ",";

    public static final String SLASH = "/";

    public static final String EMPTY = "";

    @Deprecated
    private StringUtils() {
    }

    public static boolean isBlank(final CharSequence cs) {
        return org.apache.commons.lang3.StringUtils.isBlank(cs);
    }

    public static boolean isNotBlank(final CharSequence cs) {
        return org.apache.commons.lang3.StringUtils.isNotBlank(cs);
    }

    /**
     * 20260729-新增：与 Spring 的 StringUtils.hasText 等价（用于上层 service 校验字符串是否有非空白内容）。
     * 走 Apache Commons 的 isBlank，已经覆盖 null / "" / " " / "\t" 等情况。
     */
    public static boolean hasText(final CharSequence cs) {
        return !isBlank(cs);
    }

    public static boolean isEmpty(final CharSequence cs) {
        return org.apache.commons.lang3.StringUtils.isEmpty(cs);
    }

    /**
     * 获取参数不为空值
     *
     * @param str defaultValue 要判断的value
     * @param defaultValue 默认值
     * @return value 返回值
     */
    public static String blankToDefault(String str, String defaultValue) {
        return StrUtil.blankToDefault(str, defaultValue);
    }

    public static boolean isNotEmpty(final CharSequence cs) {
        return org.apache.commons.lang3.StringUtils.isNotEmpty(cs);
    }

    public static boolean equals(final CharSequence str1, final CharSequence str2) {
        return org.apache.commons.lang3.StringUtils.equals(str1, str2);
    }

    public static boolean equalsIgnoreCase(final CharSequence str1, final CharSequence str2) {
        return org.apache.commons.lang3.StringUtils.equalsIgnoreCase(str1, str2);
    }

    public static String trim(final String str) {
        return org.apache.commons.lang3.StringUtils.trim(str);
    }

    public static String trimToEmpty(final String str) {
        return org.apache.commons.lang3.StringUtils.trimToEmpty(str);
    }

    public static String trimToNull(final String str) {
        return org.apache.commons.lang3.StringUtils.trimToNull(str);
    }

    public static String substring(final String str, int start) {
        return org.apache.commons.lang3.StringUtils.substring(str, start);
    }

    public static String substring(final String str, int start, int end) {
        return org.apache.commons.lang3.StringUtils.substring(str, start, end);
    }

    public static int indexOf(final CharSequence seq, final CharSequence searchSeq) {
        return org.apache.commons.lang3.StringUtils.indexOf(seq, searchSeq);
    }

    public static int indexOfIgnoreCase(final CharSequence str, final CharSequence searchStr) {
        return org.apache.commons.lang3.StringUtils.indexOfIgnoreCase(str, searchStr);
    }

    public static boolean contains(final CharSequence seq, final CharSequence searchSeq) {
        return org.apache.commons.lang3.StringUtils.contains(seq, searchSeq);
    }

    public static boolean containsAny(final String str, final String... searchStrs) {
        return org.apache.commons.lang3.StringUtils.containsAny(str, (CharSequence[]) searchStrs);
    }

    public static boolean containsAnyIgnoreCase(final CharSequence str, final CharSequence searchStr) {
        return org.apache.commons.lang3.StringUtils.containsAnyIgnoreCase(str, searchStr);
    }

    public static boolean containsAny(final CharSequence cs, final CharSequence... searchCharSequences) {
        return org.apache.commons.lang3.StringUtils.containsAny(cs, searchCharSequences);
    }

    public static String join(final Object[] array, final String separator) {
        return org.apache.commons.lang3.StringUtils.join(array, separator);
    }

    public static String join(final Iterable<?> iterable, final String separator) {
        return org.apache.commons.lang3.StringUtils.join(iterable, separator);
    }

    public static String[] split(final String str, final String separatorChars) {
        return org.apache.commons.lang3.StringUtils.split(str, separatorChars);
    }

    public static String[] splitPreserveAllTokens(final String str, final String separatorChars) {
        return org.apache.commons.lang3.StringUtils.splitPreserveAllTokens(str, separatorChars);
    }

    public static String capitalize(final String str) {
        return org.apache.commons.lang3.StringUtils.capitalize(str);
    }

    public static String uncapitalize(final String str) {
        return org.apache.commons.lang3.StringUtils.uncapitalize(str);
    }

    public static String upperCase(final String str) {
        return org.apache.commons.lang3.StringUtils.upperCase(str);
    }

    public static String lowerCase(final String str) {
        return org.apache.commons.lang3.StringUtils.lowerCase(str);
    }

    public static String stripStart(final String str, final String stripChars) {
        return org.apache.commons.lang3.StringUtils.stripStart(str, stripChars);
    }

    public static String stripEnd(final String str, final String stripChars) {
        return org.apache.commons.lang3.StringUtils.stripEnd(str, stripChars);
    }

    public static String replace(final String text, final String searchString, final String replacement) {
        return org.apache.commons.lang3.StringUtils.replace(text, searchString, replacement);
    }

    public static String removeStart(final String str, final String remove) {
        return org.apache.commons.lang3.StringUtils.removeStart(str, remove);
    }

    public static boolean startsWith(final CharSequence str, final CharSequence prefix) {
        return org.apache.commons.lang3.StringUtils.startsWith(str, prefix);
    }

    public static boolean endsWith(final CharSequence str, final CharSequence suffix) {
        return org.apache.commons.lang3.StringUtils.endsWith(str, suffix);
    }

    public static String defaultString(final String str) {
        return org.apache.commons.lang3.StringUtils.defaultString(str);
    }

    public static String defaultString(final String str, final String defaultStr) {
        return org.apache.commons.lang3.StringUtils.defaultString(str, defaultStr);
    }

    public static String defaultIfBlank(final String str, final String defaultStr) {
        return org.apache.commons.lang3.StringUtils.defaultIfBlank(str, defaultStr);
    }

    public static String toUnderScoreCase(final String str) {
        if (str == null) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < str.length(); i++) {
            char c = str.charAt(i);
            if (Character.isUpperCase(c) && i > 0) {
                sb.append('_');
            }
            sb.append(Character.toLowerCase(c));
        }
        return sb.toString();
    }

    public static String[] splitByCharacterType(final String str) {
        return org.apache.commons.lang3.StringUtils.splitByCharacterType(str);
    }

    public static String normalizeSpace(final String str) {
        return org.apache.commons.lang3.StringUtils.normalizeSpace(str);
    }

    public static String wrap(final String str, final String wrapWith) {
        return org.apache.commons.lang3.StringUtils.wrap(str, wrapWith);
    }

    public static boolean equalsAny(final CharSequence string, final CharSequence... searchStrings) {
        return org.apache.commons.lang3.StringUtils.equalsAny(string, searchStrings);
    }

    public static boolean equalsAnyIgnoreCase(final CharSequence string, final CharSequence... searchStrings) {
        return org.apache.commons.lang3.StringUtils.equalsAnyIgnoreCase(string, searchStrings);
    }

    public static String repeat(final String str, final int repeat) {
        return org.apache.commons.lang3.StringUtils.repeat(str, repeat);
    }

    public static int countMatches(final CharSequence seq, final CharSequence subSeq) {
        return org.apache.commons.lang3.StringUtils.countMatches(seq, subSeq);
    }

    public static String reverse(final String str) {
        return org.apache.commons.lang3.StringUtils.reverse(str);
    }

    public static String left(final String str, final int len) {
        return org.apache.commons.lang3.StringUtils.left(str, len);
    }

    public static String right(final String str, final int len) {
        return org.apache.commons.lang3.StringUtils.right(str, len);
    }

    public static String mid(final String str, final int pos, final int len) {
        return org.apache.commons.lang3.StringUtils.mid(str, pos, len);
    }

    public static int ordinalIndexOf(final CharSequence str, final CharSequence searchStr, final int n) {
        return org.apache.commons.lang3.StringUtils.ordinalIndexOf(str, searchStr, n);
    }

    public static String strip(final String str) {
        return org.apache.commons.lang3.StringUtils.strip(str);
    }

    public static String remove(final String str, final String remove) {
        return org.apache.commons.lang3.StringUtils.remove(str, remove);
    }

    public static String removeFirst(final String str, final String remove) {
        return org.apache.commons.lang3.StringUtils.removeFirst(str, remove);
    }

    public static String replaceIgnoreCase(final String text, final String searchString, final String replacement) {
        return org.apache.commons.lang3.StringUtils.replaceIgnoreCase(text, searchString, replacement);
    }

    public static String replaceEach(final String text, final String[] searchList, final String[] replacementList) {
        return org.apache.commons.lang3.StringUtils.replaceEach(text, searchList, replacementList);
    }

    public static String removeEnd(final String str, final String remove) {
        return org.apache.commons.lang3.StringUtils.removeEnd(str, remove);
    }

    public static boolean startsWithIgnoreCase(final CharSequence str, final CharSequence prefix) {
        return org.apache.commons.lang3.StringUtils.startsWithIgnoreCase(str, prefix);
    }

    public static boolean endsWithIgnoreCase(final CharSequence str, final CharSequence suffix) {
        return org.apache.commons.lang3.StringUtils.endsWithIgnoreCase(str, suffix);
    }

    public static String defaultIfEmpty(final String str, final String defaultStr) {
        return org.apache.commons.lang3.StringUtils.defaultIfEmpty(str, defaultStr);
    }

    public static String abbreviate(final String str, final int maxWidth) {
        return org.apache.commons.lang3.StringUtils.abbreviate(str, maxWidth);
    }

    public static String difference(final String str1, final String str2) {
        return org.apache.commons.lang3.StringUtils.difference(str1, str2);
    }

    public static int indexOfDifference(final CharSequence str1, final CharSequence str2) {
        return org.apache.commons.lang3.StringUtils.indexOfDifference(str1, str2);
    }

    public static boolean isAlpha(final CharSequence cs) {
        return org.apache.commons.lang3.StringUtils.isAlpha(cs);
    }

    public static boolean isNumeric(final CharSequence cs) {
        return org.apache.commons.lang3.StringUtils.isNumeric(cs);
    }

    public static boolean isWhitespace(final CharSequence cs) {
        return org.apache.commons.lang3.StringUtils.isWhitespace(cs);
    }

    public static String toEncodedString(final byte[] bytes, final java.nio.charset.Charset charset) {
        return org.apache.commons.lang3.StringUtils.toEncodedString(bytes, charset);
    }

    public static String chop(final String str) {
        return org.apache.commons.lang3.StringUtils.chop(str);
    }

    public static boolean isAllLowerCase(final CharSequence cs) {
        return org.apache.commons.lang3.StringUtils.isAllLowerCase(cs);
    }

    public static boolean isAllUpperCase(final CharSequence cs) {
        return org.apache.commons.lang3.StringUtils.isAllUpperCase(cs);
    }

    public static boolean isMixedCase(final CharSequence cs) {
        return org.apache.commons.lang3.StringUtils.isMixedCase(cs);
    }

    public static boolean isAsciiPrintable(final CharSequence cs) {
        return org.apache.commons.lang3.StringUtils.isAsciiPrintable(cs);
    }

    public static String truncate(final String str, final int maxWidth) {
        return org.apache.commons.lang3.StringUtils.truncate(str, maxWidth);
    }

    public static String truncate(final String str, final int offset, final int maxWidth) {
        return org.apache.commons.lang3.StringUtils.truncate(str, offset, maxWidth);
    }

    public static String stripToNull(final String str) {
        return org.apache.commons.lang3.StringUtils.stripToNull(str);
    }

    public static String stripToEmpty(final String str) {
        return org.apache.commons.lang3.StringUtils.stripToEmpty(str);
    }

    public static java.util.List<String> splitList(String str) {
        return splitList(str, ",");
    }

    public static java.util.List<String> splitList(String str, String separator) {
        java.util.List<String> list = new java.util.ArrayList<>();
        if (isBlank(str)) {
            return list;
        }
        String[] parts = str.split(separator);
        for (String part : parts) {
            if (isNotBlank(part)) {
                list.add(part.trim());
            }
        }
        return list;
    }

    public static String format(String template, Object... args) {
        if (isBlank(template)) {
            return template;
        }
        if (args == null || args.length == 0) {
            return template;
        }
        return String.format(template.replace("{}", "%s"), args);
    }

    /**
     * 查找指定字符串是否匹配指定字符串列表中的任意一个字符串
     *
     * @param str  指定字符串
     * @param patterns 需要检查的字符串数组
     * @return 是否匹配
     */
    public static boolean matches(String str, List<String> patterns) {
        if (str == null || patterns == null || patterns.isEmpty()) {
            return false;
        }
        for (String pattern : patterns) {
            if (pattern != null && isMatch(pattern, str)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 切分字符串自定义转换(分隔符默认逗号)
     *
     * @param str    被切分的字符串
     * @param mapper 自定义转换
     * @return 分割后的数据列表
     */
    public static <T> List<T> splitTo(String str, Function<? super Object, T> mapper) {
        return splitTo(str, SEPARATOR, mapper);
    }

    /**
     * 切分字符串自定义转换
     *
     * @param str       被切分的字符串
     * @param separator 分隔符
     * @param mapper    自定义转换
     * @return 分割后的数据列表
     */
    public static <T> List<T> splitTo(String str, String separator, Function<? super Object, T> mapper) {
        if (isBlank(str)) {
            return new ArrayList<>(0);
        }
        return StrUtil.split(str, separator)
            .stream()
            .filter(Objects::nonNull)
            .map(mapper)
            .filter(Objects::nonNull)
            .collect(Collectors.toList());
    }

    /**
     * 将可迭代对象中的元素使用逗号拼接成字符串
     *
     * @param iterable 可迭代对象，如 List、Set 等
     * @return 拼接后的字符串
     */
    public static String joinComma(Iterable<?> iterable) {
        return org.apache.commons.lang3.StringUtils.join(iterable, SEPARATOR);
    }

    /**
     * 将数组中的元素使用逗号拼接成字符串
     *
     * @param array 任意类型的数组
     * @return 拼接后的字符串
     */
    public static String joinComma(Object[] array) {
        return org.apache.commons.lang3.StringUtils.join(array, SEPARATOR);
    }

    /**
     * 判断字符串是否以指定前缀开头
     *
     * @param str     字符串
     * @param prefixs 前缀数组
     * @return 是否以任意一个前缀开头
     */
    public static boolean startWithAnyIgnoreCase(CharSequence str, CharSequence... prefixs) {
        if (str == null || prefixs == null || prefixs.length == 0) {
            return false;
        }
        for (CharSequence prefix : prefixs) {
            if (org.apache.commons.lang3.StringUtils.startsWithIgnoreCase(str.toString(), prefix.toString())) {
                return true;
            }
        }
        return false;
    }

    /**
     * 判断字符串是否为http(s)链接
     *
     * @param link 字符串
     * @return 是否为http(s)链接
     */
    public static boolean ishttp(String link) {
        return isNotBlank(link) && (link.startsWith("http://") || link.startsWith("https://"));
    }

    /**
     * 获取字符串最后出现位置之后的子字符串
     *
     * @param str          原字符串
     * @param separator    分隔符
     * @return 分隔符之后的子字符串
     */
    public static String substringAfterLast(String str, String separator) {
        return org.apache.commons.lang3.StringUtils.substringAfterLast(str, separator);
    }

    /**
     * 判断url是否与规则配置
     *
     * @param pattern 匹配规则
     * @param url     需要匹配的url
     * @return 是否匹配
     */
    public static boolean isMatch(String pattern, String url) {
        org.springframework.util.AntPathMatcher matcher = new org.springframework.util.AntPathMatcher();
        return matcher.match(pattern, url);
    }
}
