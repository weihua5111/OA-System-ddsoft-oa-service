package org.flowengine.common.core.utils;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.convert.Convert;
import cn.hutool.core.lang.Validator;
import cn.hutool.core.util.StrUtil;
import org.springframework.util.AntPathMatcher;

import java.nio.charset.Charset;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 字符串工具类（轻量门面：仅依赖 hutool + JDK，不再继承 commons-lang3）
 *
 * <p>历史实现继承了 {@code org.apache.commons.lang3.StringUtils}，随着 commons-lang3 升级到 3.20.0，
 * lang3 废弃了大批 {@code *IgnoreCase} 方法，继承关系把废弃签名传播到全仓 300+ 个调用点，
 * 每次编译都会刷出大量 deprecation 警告，既淹没真实告警也埋下未来被移除的隐患。</p>
 *
 * <p>此处改为「显式转发」：类内自持全部方法，内部统一用 hutool {@code StrUtil} 实现，
 * 语义与 lang3 严格对齐，调用方零改动，且从根上切断对 lang3 废弃 API 的引用。</p>
 *
 * @author 陈伟华
 * @since 2026-10-05 去掉 lang3 继承，改为自持转发（chenweihua）
 */
public class StringUtils {

    public static final String SEPARATOR = ",";

    public static final String COMMA = ",";

    public static final String SLASH = "/";

    public static final String EMPTY = "";

    @Deprecated
    private StringUtils() {
    }

    /**
     * 判断字符串是否有非空白内容（与 Spring StringUtils.hasText 等价）
     *
     * @param cs 字符序列
     * @return true=有内容，false=空或纯空白
     */
    public static boolean hasText(final CharSequence cs) {
        return !isBlank(cs);
    }

    /**
     * 获取参数不为空值
     *
     * @param str defaultValue 要判断的value
     * @return value 返回值
     */
    public static String blankToDefault(String str, String defaultValue) {
        return StrUtil.blankToDefault(str, defaultValue);
    }

    /**
     * * 判断一个字符串是否为空串
     *
     * @param str String
     * @return true：为空 false：非空
     */
    public static boolean isEmpty(String str) {
        return StrUtil.isEmpty(str);
    }

    /**
     * * 判断一个字符串是否为非空串
     *
     * @param str String
     * @return true：非空串 false：空串
     */
    public static boolean isNotEmpty(String str) {
        return !isEmpty(str);
    }

    /**
     * 去空格
     */
    public static String trim(String str) {
        return StrUtil.trim(str);
    }

    /**
     * 截取字符串
     *
     * @param str   字符串
     * @param start 开始
     * @return 结果
     */
    public static String substring(final String str, int start) {
        return substring(str, start, str.length());
    }

    /**
     * 截取字符串
     *
     * @param str   字符串
     * @param start 开始
     * @param end   结束
     * @return 结果
     */
    public static String substring(final String str, int start, int end) {
        return StrUtil.sub(str, start, end);
    }

    /**
     * 格式化文本, {} 表示占位符<br>
     * 此方法只是简单将占位符 {} 按照顺序替换为参数<br>
     * 如果想输出 {} 使用 \\转义 { 即可，如果想输出 {} 之前的 \ 使用双转义符 \\\\ 即可<br>
     * 例：<br>
     * 通常使用：format("this is {} for {}", "a", "b") -> this is a for b<br>
     * 转义{}： format("this is \\{} for {}", "a", "b") -> this is {} for a<br>
     * 转义\： format("this is \\\\{} for {}", "a", "b") -> this is \a for b<br>
     *
     * @param template 文本模板，被替换的部分用 {} 表示
     * @param params   参数值
     * @return 格式化后的文本
     */
    public static String format(String template, Object... params) {
        return StrUtil.format(template, params);
    }

    /**
     * 是否为http(s)://开头
     *
     * @param link 链接
     * @return 结果
     */
    public static boolean ishttp(String link) {
        return Validator.isUrl(link);
    }

    /**
     * 字符串转set
     *
     * @param str 字符串
     * @param sep 分隔符
     * @return set集合
     */
    public static Set<String> str2Set(String str, String sep) {
        return new HashSet<>(str2List(str, sep, true, false));
    }

    /**
     * 字符串转list
     *
     * @param str         字符串
     * @param sep         分隔符
     * @param filterBlank 过滤纯空白
     * @param trim        去掉首尾空白
     * @return list集合
     */
    public static List<String> str2List(String str, String sep, boolean filterBlank, boolean trim) {
        List<String> list = new ArrayList<>();
        if (isEmpty(str)) {
            return list;
        }

        // 过滤空白字符串
        if (filterBlank && isBlank(str)) {
            return list;
        }
        String[] split = str.split(sep);
        for (String string : split) {
            if (filterBlank && isBlank(string)) {
                continue;
            }
            if (trim) {
                string = trim(string);
            }
            list.add(string);
        }

        return list;
    }

    /**
     * 查找指定字符串是否包含指定字符串列表中的任意一个字符串同时串忽略大小写
     *
     * @param cs                  指定字符串
     * @param searchCharSequences 需要检查的字符串数组
     * @return 是否包含任意一个字符串
     */
    public static boolean containsAnyIgnoreCase(CharSequence cs, CharSequence... searchCharSequences) {
        return StrUtil.containsAnyIgnoreCase(cs, searchCharSequences);
    }

    /**
     * 驼峰转下划线命名
     */
    public static String toUnderScoreCase(String str) {
        return StrUtil.toUnderlineCase(str);
    }

    /**
     * 是否包含字符串
     *
     * @param str  验证字符串
     * @param strs 字符串组
     * @return 包含返回true
     */
    public static boolean inStringIgnoreCase(String str, String... strs) {
        return StrUtil.equalsAnyIgnoreCase(str, strs);
    }

    /**
     * 将下划线大写方式命名的字符串转换为驼峰式。如果转换前的下划线大写方式命名的字符串为空，则返回空字符串。 例如：HELLO_WORLD->HelloWorld
     *
     * @param name 转换前的下划线大写方式命名的字符串
     * @return 转换后的驼峰式命名的字符串
     */
    public static String convertToCamelCase(String name) {
        return StrUtil.upperFirst(StrUtil.toCamelCase(name));
    }

    /**
     * 驼峰式命名法 例如：user_name->userName
     */
    public static String toCamelCase(String s) {
        return StrUtil.toCamelCase(s);
    }

    /**
     * 查找指定字符串是否匹配指定字符串列表中的任意一个字符串
     *
     * @param str  指定字符串
     * @param strs 需要检查的字符串数组
     * @return 是否匹配
     */
    public static boolean matches(String str, List<String> strs) {
        if (isEmpty(str) || CollUtil.isEmpty(strs)) {
            return false;
        }
        for (String pattern : strs) {
            if (isMatch(pattern, str)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 判断url是否与规则配置:
     * ? 表示单个字符;
     * * 表示一层路径内的任意字符串，不可跨层级;
     * ** 表示任意层路径;
     *
     * @param pattern 匹配规则
     * @param url     需要匹配的url
     */
    public static boolean isMatch(String pattern, String url) {
        AntPathMatcher matcher = new AntPathMatcher();
        return matcher.match(pattern, url);
    }

    /**
     * 数字左边补齐0，使之达到指定长度。注意，如果数字转换为字符串后，长度大于size，则只保留 最后size个字符。
     *
     * @param num  数字对象
     * @param size 字符串指定长度
     * @return 返回数字的字符串格式，该字符串为指定长度。
     */
    public static String padl(final Number num, final int size) {
        return padl(num.toString(), size, '0');
    }

    /**
     * 字符串左补齐。如果原始字符串s长度大于size，则只保留最后size个字符。
     *
     * @param s    原始字符串
     * @param size 字符串指定长度
     * @param c    用于补齐的字符
     * @return 返回指定长度的字符串，由原字符串左补齐或截取得到。
     */
    public static String padl(final String s, final int size, final char c) {
        final StringBuilder sb = new StringBuilder(size);
        if (s != null) {
            final int len = s.length();
            if (s.length() <= size) {
                sb.append(Convert.toStr(c).repeat(size - len));
                sb.append(s);
            } else {
                return s.substring(len - size, len);
            }
        } else {
            sb.append(Convert.toStr(c).repeat(Math.max(0, size)));
        }
        return sb.toString();
    }

    /**
     * 切分字符串(分隔符默认逗号)
     *
     * @param str 被切分的字符串
     * @return 分割后的数据列表
     */
    public static List<String> splitList(String str) {
        return splitTo(str, Convert::toStr);
    }

    /**
     * 切分字符串
     *
     * @param str       被切分的字符串
     * @param separator 分隔符
     * @return 分割后的数据列表
     */
    public static List<String> splitList(String str, String separator) {
        return splitTo(str, separator, Convert::toStr);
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
     * 不区分大小写检查 CharSequence 是否以指定的前缀开头。
     *
     * @param str     要检查的 CharSequence 可能为 null
     * @param prefixs 要查找的前缀可能为 null
     * @return 是否包含
     */
    public static boolean startWithAnyIgnoreCase(CharSequence str, CharSequence... prefixs) {
        // 判断是否是以指定字符串开头
        for (CharSequence prefix : prefixs) {
            if (StringUtils.startsWithIgnoreCase(str, prefix)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 将字符串从源字符集转换为目标字符集
     *
     * @param input       原始字符串
     * @param fromCharset 源字符集
     * @param toCharset   目标字符集
     * @return 转换后的字符串
     */
    public static String convert(String input, Charset fromCharset, Charset toCharset) {
        if (isBlank(input)) {
            return input;
        }
        try {
            // 从源字符集获取字节
            byte[] bytes = input.getBytes(fromCharset);
            // 使用目标字符集解码
            return new String(bytes, toCharset);
        } catch (Exception e) {
            return input;
        }
    }
    /**
     * 将可迭代对象中的元素使用逗号拼接成字符串
     *
     * @param iterable 可迭代对象，如 List、Set 等
     * @return 拼接后的字符串
     */
    public static String joinComma(Iterable<?> iterable) {
        return StringUtils.join(iterable, SEPARATOR);
    }

    /**
     * 将数组中的元素使用逗号拼接成字符串
     *
     * @param array 任意类型的数组
     * @return 拼接后的字符串
     */
    public static String joinComma(Object[] array) {
        return StringUtils.join(array, SEPARATOR);
    }

    /**
     * 判断字符串是否包含数组中任意一个字符串
     *
     * @param str 字符串
     * @param searchStrs 需要检查的字符串数组
     * @return 是否包含任意一个字符串
     */
    public static boolean containsAny(String str, String... searchStrs) {
        if (isEmpty(str) || searchStrs == null || searchStrs.length == 0) {
            return false;
        }
        for (String searchStr : searchStrs) {
            if (str.contains(searchStr)) {
                return true;
            }
        }
        return false;
    }

    // ============================ 以下为自持转发实现 ============================
    // 说明：原继承 org.apache.commons.lang3.StringUtils 的常用方法，在此显式补齐。
    // 内部统一使用 hutool StrUtil 实现，语义与原 lang3 版本对齐，且不引入任何废弃 API。
    // @since 2026-10-05 @author chenweihua

    /**
     * 判断字符序列是否为空或仅含空白（等价 lang3 {@code isBlank}）
     *
     * @param cs 字符序列
     * @return true=空白
     */
    public static boolean isBlank(final CharSequence cs) {
        return StrUtil.isBlank(cs);
    }

    /**
     * 判断字符序列是否有实际内容（等价 lang3 {@code isNotBlank}）
     *
     * @param cs 字符序列
     * @return true=非空白
     */
    public static boolean isNotBlank(final CharSequence cs) {
        return StrUtil.isNotBlank(cs);
    }

    /**
     * 判断字符串数组是否含空元素（等价 lang3 {@code isAnyEmpty}）
     *
     * @param css 字符串数组
     * @return true=存在空元素
     */
    public static boolean isAnyEmpty(final CharSequence... css) {
        if (css == null || css.length == 0) {
            return true;
        }
        for (final CharSequence cs : css) {
            if (StrUtil.isEmpty(cs)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 判断两个字符序列是否相等（等价 lang3 {@code equals}）
     *
     * @param cs1 字符序列1
     * @param cs2 字符序列2
     * @return true=相等
     */
    public static boolean equals(final CharSequence cs1, final CharSequence cs2) {
        return StrUtil.equals(cs1, cs2);
    }

    /**
     * 判断两个字符序列忽略大小写是否相等（等价 lang3 {@code equalsIgnoreCase}）
     *
     * @param cs1 字符序列1
     * @param cs2 字符序列2
     * @return true=忽略大小写相等
     */
    public static boolean equalsIgnoreCase(final CharSequence cs1, final CharSequence cs2) {
        return StrUtil.equalsIgnoreCase(cs1, cs2);
    }

    /**
     * 判断字符序列是否与候选集合中任意一个相等（等价 lang3 {@code equalsAny}）
     *
     * @param cs          待判定字符序列
     * @param searchStrs  候选集合（可变参数）
     * @return true=命中任意一个
     */
    public static boolean equalsAny(final CharSequence cs, final CharSequence... searchStrs) {
        return StrUtil.equalsAny(cs, searchStrs);
    }

    /**
     * 判断字符序列是否与候选集合中任意一个忽略大小写相等（等价 lang3 {@code equalsAnyIgnoreCase}）
     *
     * @param cs          待判定字符序列
     * @param searchStrs  候选集合（可变参数）
     * @return true=忽略大小写命中任意一个
     */
    public static boolean equalsAnyIgnoreCase(final CharSequence cs, final CharSequence... searchStrs) {
        return StrUtil.equalsAnyIgnoreCase(cs, searchStrs);
    }

    /**
     * 判断字符序列是否以指定前缀开头（等价 lang3 {@code startsWith}）
     *
     * @param str    字符序列
     * @param prefix 前缀
     * @return true=以 prefix 开头
     */
    public static boolean startsWith(final CharSequence str, final CharSequence prefix) {
        return StrUtil.startWith(str, prefix);
    }

    /**
     * 判断字符序列是否以指定前缀开头（忽略大小写）（替代 lang3 已废弃的 {@code startsWithIgnoreCase}）
     *
     * @param str    字符序列
     * @param prefix 前缀
     * @return true=忽略大小写以 prefix 开头
     */
    public static boolean startsWithIgnoreCase(final CharSequence str, final CharSequence prefix) {
        return StrUtil.startWithIgnoreCase(str, prefix);
    }

    /**
     * 判断字符序列是否以指定后缀结尾（等价 lang3 {@code endsWith}）
     *
     * @param str    字符序列
     * @param suffix 后缀
     * @return true=以 suffix 结尾
     */
    public static boolean endsWith(final CharSequence str, final CharSequence suffix) {
        return StrUtil.endWith(str, suffix);
    }

    /**
     * 判断字符序列是否以候选后缀中任意一个结尾（等价 lang3 {@code endsWithAny}）
     *
     * @param str      字符序列
     * @param suffixes 候选后缀（可变参数）
     * @return true=命中任意一个后缀
     */
    public static boolean endsWithAny(final CharSequence str, final CharSequence... suffixes) {
        if (StrUtil.isEmpty(str) || suffixes == null || suffixes.length == 0) {
            return false;
        }
        for (final CharSequence suffix : suffixes) {
            if (StrUtil.endWith(str, suffix)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 判断字符序列是否包含指定子串（等价 lang3 {@code contains}）
     *
     * @param seq       字符序列
     * @param searchSeq 子串
     * @return true=包含
     */
    public static boolean contains(final CharSequence seq, final CharSequence searchSeq) {
        return StrUtil.contains(seq, searchSeq);
    }

    /**
     * 首字符大写（等价 lang3 {@code capitalize}）
     *
     * @param str 字符串
     * @return 首字母大写结果
     */
    public static String capitalize(final String str) {
        return StrUtil.upperFirst(str);
    }

    /**
     * 字符串替换（等价 lang3 {@code replace(String,String,String)}）
     *
     * @param text        原字符串
     * @param searchString 待替换子串
     * @param replacement  替换串
     * @return 替换结果
     */
    public static String replace(final String text, final String searchString, final String replacement) {
        if (isEmpty(text) || isEmpty(searchString) || replacement == null) {
            return text;
        }
        return StrUtil.replace(text, searchString, replacement);
    }

    /**
     * 按分隔符切分字符串（等价 lang3 {@code split(String,String)}）
     *
     * @param str 原字符串
     * @param separatorChars 分隔符（可多字符）
     * @return 切分数组；原串为空时返回 null（与 lang3 一致）
     */
    public static String[] split(final String str, final String separatorChars) {
        if (str == null || str.isEmpty()) {
            return null;
        }
        return StrUtil.splitToArray(str, separatorChars);
    }

    /**
     * 按分隔符切分字符串并保留所有 token（含空串）（等价 lang3 {@code splitPreserveAllTokens}）
     *
     * @param str 原字符串
     * @param separatorChars 分隔符
     * @return 切分数组
     */
    public static String[] splitPreserveAllTokens(final String str, final String separatorChars) {
        if (str == null) {
            return null;
        }
        // 保留全部 token（不去空白、不忽略空串），语义对齐 lang3 splitPreserveAllTokens
        return StrUtil.split(str, separatorChars, 0, false, false).toArray(new String[0]);
    }

    /**
     * 多对一字符串批量替换（等价 lang3 {@code replaceEach}）
     *
     * @param text         原字符串
     * @param searchList   待替换子串数组
     * @param replacementList 替换串数组（与 searchList 一一对应）
     * @return 替换结果；text 为空返回原值
     */
    public static String replaceEach(final String text, final String[] searchList, final String[] replacementList) {
        if (isEmpty(text) || searchList == null || replacementList == null
            || searchList.length == 0 || searchList.length != replacementList.length) {
            return text;
        }
        String result = text;
        for (int i = 0; i < searchList.length; i++) {
            if (searchList[i] == null || replacementList[i] == null) {
                continue;
            }
            result = result.replace(searchList[i], replacementList[i]);
        }
        return result;
    }

    /**
     * 取最后一次出现分隔符之后的内容（等价 lang3 {@code substringAfterLast(String,String)}）
     *
     * @param str       原字符串
     * @param separator 分隔符
     * @return 分隔符之后的内容；未出现时返回空串
     */
    public static String substringAfterLast(final String str, final String separator) {
        if (isEmpty(str)) {
            return str;
        }
        if (isEmpty(separator)) {
            return EMPTY;
        }
        return StrUtil.subAfter(str, separator, true);
    }

    /**
     * 去除字符串首尾空白，null 安全返回空串（等价 lang3 {@code trimToEmpty}）
     *
     * @param str 原字符串
     * @return 去空白结果，null 转空串
     */
    public static String trimToEmpty(final String str) {
        return str == null ? EMPTY : StrUtil.trim(str);
    }

    /**
     * 忽略大小写查找子串首次出现位置（替代 lang3 已废弃的 {@code indexOfIgnoreCase}）
     *
     * @param str       字符序列
     * @param searchStr 子串
     * @return 下标，未找到返回 -1
     */
    public static int indexOfIgnoreCase(final CharSequence str, final CharSequence searchStr) {
        return StrUtil.indexOfIgnoreCase(str, searchStr, 0);
    }

    /**
     * 查找子串第 ordinal 次出现位置（等价 lang3 {@code ordinalIndexOf}）
     *
     * @param str       字符序列
     * @param searchStr 子串
     * @param ordinal   第几次出现（从 1 开始）
     * @return 下标，未找到返回 -1
     */
    public static int ordinalIndexOf(final CharSequence str, final CharSequence searchStr, final int ordinal) {
        return StrUtil.ordinalIndexOf(str, searchStr, ordinal);
    }

    /**
     * 移除字符串前缀，不存在时原样返回（等价 lang3 {@code removeStart(String,String)}）
     *
     * @param str    原字符串
     * @param remove 待移除前缀
     * @return 移除结果
     */
    public static String removeStart(final String str, final String remove) {
        if (isEmpty(str) || isEmpty(remove)) {
            return str;
        }
        return StrUtil.removePrefix(str, remove);
    }

    /**
     * 以指定分隔符拼接数组元素（等价 lang3 {@code join(Object[],String)}）
     *
     * @param array     数组
     * @param separator 分隔符
     * @return 拼接结果
     */
    public static String join(final Object[] array, final String separator) {
        return cn.hutool.core.util.ArrayUtil.join(array, separator);
    }

    /**
     * 以指定分隔符拼接可迭代对象元素（等价 lang3 {@code join(Iterable, String)}）
     *
     * @param iterable  可迭代对象
     * @param separator 分隔符
     * @return 拼接结果
     */
    public static String join(final Iterable<?> iterable, final String separator) {
        return CollUtil.join(iterable, separator);
    }

}
