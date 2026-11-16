package org.flowengine.dataquery.infrastructure.excel;

import cn.idev.excel.FastExcel;
import cn.idev.excel.enums.ReadDefaultReturnEnum;
import cn.idev.excel.read.listener.PageReadListener;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.dataquery.domain.constant.DataQueryCodes;
import org.flowengine.dataquery.domain.ports.ExcelTableReader;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 表格读取实现：xlsx / xls 走 FastExcel，csv 走内置解析。
 *
 * <p>20261116-chenweihua：按**无模型 Map** 读，因为表头是运行时才知道的
 * （用户上传什么表、表头在第几行都由配置决定），没法用编译期 VO 去接。
 *
 * <p><b>FastExcel 三个坑（与 CrmExcelReaderImpl 同源，直接复用已验证写法）</b>：
 * <ol>
 *   <li>必须显式 {@code readDefaultReturn(STRING)}：否则 ModelBuildEventListener
 *       的目标类型为 null，**所有单元格都变 null**（表现为「读到行但每格全空」）。</li>
 *   <li>必须显式 {@code headRowNumber(0)}：默认会把第 1 行当表头消费掉，
 *       而配置里的「表头行」可能是第 3 行、第 5 行，表头行本身必须留在数据里。</li>
 *   <li>行类型必须是 {@code Map<Integer,Object>}：声明成 String 只是编译期的事，
 *       运行时值可能是 BigDecimal/Boolean，按 String 取会 ClassCastException。</li>
 * </ol>
 *
 * <p>数字单元格要还原成原文（{@code stripTrailingZeros().toPlainString()}），
 * 否则手机号/身份证会被读成 {@code 1.3800138E10}，查询永远匹配不上。
 */
@Slf4j
@Component("dataQueryExcelReader")
public class ExcelTableReaderImpl implements ExcelTableReader {

    private static final int PAGE_SIZE = 100;

    @Override
    public List<List<String>> readAllRows(InputStream in, String fileName) {
        String lower = fileName == null ? "" : fileName.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".csv")) {
            return readCsv(in);
        }
        if (!lower.endsWith(".xlsx") && !lower.endsWith(".xls")) {
            throw new ServiceException("仅支持 xlsx、xls、csv 格式的表格");
        }
        return readExcel(in);
    }

    private List<List<String>> readExcel(InputStream in) {
        List<Map<Integer, Object>> rawRows = new ArrayList<>();
        // 行数上限在「解析阶段」就要生效：FastExcel 需要连续读取，若等整本读完再判 1 万行，
        // 超大表已经全部进了堆内存。这里超过 MAX_SCAN_ROWS 后不再保留行，读完立刻报错。
        boolean[] overflow = {false};
        try {
            FastExcel.read(in, new PageReadListener<Map<Integer, Object>>(batch -> {
                        int room = DataQueryCodes.MAX_SCAN_ROWS - rawRows.size();
                        if (room <= 0) {
                            overflow[0] = true;
                            return;
                        }
                        if (batch.size() > room) {
                            rawRows.addAll(batch.subList(0, room));
                            overflow[0] = true;
                            return;
                        }
                        rawRows.addAll(batch);
                    }, PAGE_SIZE))
                    .readDefaultReturn(ReadDefaultReturnEnum.STRING)
                    .headRowNumber(0)
                    .sheet()
                    .doRead();
        } catch (Exception e) {
            log.warn("读取 Excel 失败", e);
            throw new ServiceException("文件解析失败，请确认是 xlsx / xls 格式且未损坏");
        }
        if (overflow[0]) {
            throw new ServiceException("表格行数超过上限（数据行最多 " + DataQueryCodes.MAX_DATA_ROWS
                    + " 行），请拆分表格后再上传");
        }
        if (rawRows.isEmpty()) {
            throw new ServiceException("表格没有读到任何内容");
        }
        List<List<String>> rows = new ArrayList<>(rawRows.size());
        for (Map<Integer, Object> raw : rawRows) {
            rows.add(toRow(raw));
        }
        log.info("Excel 读取完成：{} 行", rows.size());
        return rows;
    }

    /**
     * 一行原始 Map → 定长字符串列表。
     * 列宽取本行最大下标 + 1（不同行尾部列数可能不同，交由领域层按表头列取用）。
     */
    private List<String> toRow(Map<Integer, Object> raw) {
        int size = raw.keySet().stream().mapToInt(Integer::intValue).max().orElse(-1) + 1;
        List<String> row = new ArrayList<>(Math.max(size, 1));
        for (int i = 0; i < size; i++) {
            row.add(toText(raw.get(i)));
        }
        return row;
    }

    private String toText(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof BigDecimal number) {
            return number.stripTrailingZeros().toPlainString().trim();
        }
        if (value instanceof Double number) {
            return BigDecimal.valueOf(number).stripTrailingZeros().toPlainString().trim();
        }
        if (value instanceof Float number) {
            return BigDecimal.valueOf(number.doubleValue()).stripTrailingZeros().toPlainString().trim();
        }
        return String.valueOf(value).trim();
    }

    // ------------------------------------------------------------------ CSV

    /**
     * CSV：先按 UTF-8 严格解码，失败再按 GBK 解 —— Windows 版 Excel 导出的
     * 中文 CSV 默认是 GBK，只按 UTF-8 读会得到一整片乱码，用户不会意识到是编码问题。
     */
    private List<List<String>> readCsv(InputStream in) {
        byte[] bytes;
        try {
            bytes = in.readAllBytes();
        } catch (Exception e) {
            log.warn("读取 CSV 失败", e);
            throw new ServiceException("文件解析失败，请确认是 csv 格式且未损坏");
        }
        String text = decode(bytes);
        List<List<String>> rows = parseCsv(text);
        if (rows.isEmpty()) {
            throw new ServiceException("表格没有读到任何内容");
        }
        log.info("CSV 读取完成：{} 行", rows.size());
        return rows;
    }

    private String decode(byte[] bytes) {
        String text = tryDecode(bytes, StandardCharsets.UTF_8);
        if (text == null) {
            text = tryDecode(bytes, Charset.forName("GBK"));
        }
        if (text == null) {
            throw new ServiceException("CSV 文件编码无法识别，请另存为 UTF-8 或 xlsx 后重试");
        }
        // 去掉 BOM，否则第一列表头会带上 \uFEFF，与用户看到的列名对不上
        if (text.startsWith("\uFEFF")) {
            text = text.substring(1);
        }
        return text;
    }

    private String tryDecode(byte[] bytes, Charset charset) {
        try {
            return charset.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(java.nio.ByteBuffer.wrap(bytes))
                    .toString();
        } catch (CharacterCodingException e) {
            return null;
        }
    }

    /** 逐字符扫描的 CSV 解析：支持引号包裹、双引号转义（""）、CRLF */
    private List<List<String>> parseCsv(String text) {
        List<List<String>> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean inQuotes = false;
        int length = text.length();
        for (int i = 0; i < length; i++) {
            char c = text.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < length && text.charAt(i + 1) == '"') {
                        field.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    field.append(c);
                }
                continue;
            }
            switch (c) {
                case '"' -> inQuotes = true;
                case ',' -> {
                    row.add(field.toString().trim());
                    field.setLength(0);
                }
                case '\n' -> {
                    row.add(field.toString().trim());
                    field.setLength(0);
                    appendRow(rows, row);
                    row = new ArrayList<>();
                }
                case '\r' -> {
                    // 交给 \n 处理，CRLF 的两个字符只算一次换行
                }
                default -> field.append(c);
            }
        }
        row.add(field.toString().trim());
        appendRow(rows, row);
        return rows;
    }

    /** 追加一行，并在解析过程中就地守住行数上限（CSV 也可以很大，不能等读完再判） */
    private void appendRow(List<List<String>> rows, List<String> row) {
        if (isBlankRow(row)) {
            return;
        }
        rows.add(row);
        if (rows.size() > DataQueryCodes.MAX_SCAN_ROWS) {
            throw new ServiceException("表格行数超过上限（数据行最多 " + DataQueryCodes.MAX_DATA_ROWS
                    + " 行），请拆分表格后再上传");
        }
    }

    private boolean isBlankRow(List<String> row) {
        for (String cell : row) {
            if (cell != null && !cell.isEmpty()) {
                return false;
            }
        }
        return true;
    }
}
