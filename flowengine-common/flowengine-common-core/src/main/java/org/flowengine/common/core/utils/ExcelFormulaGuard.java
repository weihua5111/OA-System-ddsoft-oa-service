package org.flowengine.common.core.utils;

/**
 * Excel 公式注入（CSV/Formula Injection）防护工具。
 *
 * <p>导出单元格若把用户可控字符串原样交给 POI/EasyExcel/FastExcel/Hutool 写入，
 * 以 {@code = + - @}（以及制表符、回车）开头的文本会被 Excel 识别为公式，
 * 打开文件时可执行 {@code =HYPERLINK(...)}、{@code =DDE(...)} 等，造成外链请求或命令执行。
 *
 * <p>防护方式：对危险前缀前置单引号 {@code '}。Excel 会把带前导单引号的内容强制当作文本，
 * 且单引号本身不显示，因此用户看到的仍是原始内容。该做法兼容 POI 与各家族 Excel 库。
 *
 * <p>注意：数字类型（Number）应由调用方走数值写入分支，不要传入本方法——
 * 否则 "-123" 这类数值字符串会被强制转成文本。
 *
 * @author flowengine
 */
public final class ExcelFormulaGuard {

    /** Excel 识别为公式的危险首字符。 */
    private static final char[] DANGEROUS_PREFIXES = {'=', '+', '-', '@', '\t', '\r'};

    private ExcelFormulaGuard() {
    }

    /**
     * 转义用户可控字符串，阻断公式注入。
     *
     * @param value 原始字符串，可为 null
     * @return 安全字符串；null 原样返回，危险前缀前置单引号后返回
     */
    public static String safe(String value) {
        if (value == null || value.isEmpty()) {
            return value;
        }
        char first = value.charAt(0);
        for (char dangerous : DANGEROUS_PREFIXES) {
            if (first == dangerous) {
                return "'" + value;
            }
        }
        return value;
    }

    /**
     * 转义任意对象：非 null 时取 {@code toString()} 再套用 {@link #safe(String)}。
     * 供单元格值确定是文本的导出路径使用。
     *
     * @param value 原始对象，可为 null
     * @return 安全字符串或 null
     */
    public static String safe(Object value) {
        return value == null ? null : safe(value.toString());
    }

    /**
     * 仅当对象是字符串时转义，其余类型（Number/Date/Boolean 等）原样返回。
     * 供组装 {@code List<Object>} / {@code Map<String,Object>} 数据行时使用——
     * 避免把数值强制转成文本、破坏单元格数据类型。
     *
     * @param value 原始对象，可为 null
     * @return 转义后的字符串，或原样的非字符串对象
     */
    public static Object safeIfString(Object value) {
        return value instanceof String str ? safe(str) : value;
    }
}
