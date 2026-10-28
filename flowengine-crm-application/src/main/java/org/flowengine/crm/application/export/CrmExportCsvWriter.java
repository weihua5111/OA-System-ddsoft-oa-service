package org.flowengine.crm.application.export;

import org.flowengine.crm.application.cmd.CrmExportColumn;

import java.io.BufferedWriter;
import java.io.IOException;
import java.util.List;

/**
 * CSV 写出器（只管 CSV 语法，不管取值）。
 *
 * <p>20261026-chenweihua：
 * <ul>
 *   <li><b>UTF-8 BOM</b>：Excel 打开没有 BOM 的 UTF-8 CSV 会按本地编码猜，中文全是乱码。
 *       BOM 由调用方在写首行前输出（{@link #BOM}）。</li>
 *   <li><b>逗号分隔</b>，含逗号 / 引号 / 换行的值用双引号包住、内部双引号翻倍 ——
 *       不转义的话，备注里一个逗号就能把一列挤成两列，整张表错位。</li>
 * </ul>
 */
public final class CrmExportCsvWriter {

    /** UTF-8 BOM 字符 */
    public static final char BOM = '\uFEFF';

    /** 列分隔符 */
    private static final char SEPARATOR = ',';

    /** 行结束符：用 CRLF，Excel 与 WPS 都认 */
    private static final String LINE_END = "\r\n";

    private CrmExportCsvWriter() {
    }

    /** 写表头 */
    public static void writeHeader(BufferedWriter writer, List<CrmExportColumn> columns) throws IOException {
        for (int i = 0; i < columns.size(); i++) {
            if (i > 0) {
                writer.write(SEPARATOR);
            }
            writer.write(escape(columns.get(i).getTitle()));
        }
        writer.write(LINE_END);
    }

    /** 写一行数据（取值已由调用方处理好） */
    public static void writeRow(BufferedWriter writer, List<String> values) throws IOException {
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) {
                writer.write(SEPARATOR);
            }
            writer.write(escape(values.get(i)));
        }
        writer.write(LINE_END);
    }

    /**
     * CSV 转义：含逗号 / 引号 / 换行的值用双引号包住，内部双引号翻倍。
     */
    public static String escape(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        boolean needQuote = value.indexOf(SEPARATOR) >= 0
                || value.indexOf('"') >= 0
                || value.indexOf('\n') >= 0
                || value.indexOf('\r') >= 0;
        if (!needQuote) {
            return value;
        }
        return '"' + value.replace("\"", "\"\"") + '"';
    }
}
