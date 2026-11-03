package org.flowengine.crm.infrastructure.excel;

import cn.idev.excel.FastExcel;
import cn.idev.excel.enums.ReadDefaultReturnEnum;
import cn.idev.excel.read.listener.PageReadListener;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.crm.domain.imports.CrmExcelReaderPort;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Excel 读取器实现（BP-06）。
 *
 * <p>20261102-chenweihua：批量导入要读的是「表头 + 一堆行」，
 * 而 fastexcel 的常用写法是「映射成一个 VO」——
 * 但导入的模板是**运行时才知道**的（用户下的那份 Excel 表头是什么就按什么解析），
 * 没法用编译期确定的 VO 去接。
 *
 * <p>所以这里按**无模型的 Map 读**（{@code Map<Integer, Object>}），
 * 再由上层的 {@code CrmImportTemplate} 把「第几列」翻译成「哪个业务字段」。
 *
 * <p><b>三个 fastexcel 的坑（踩过才知道，写在这里免得再踩）</b>：
 * <ol>
 *   <li><b>必须显式 {@code readDefaultReturn(STRING)}</b>：
 *       不设时 fastexcel 走 {@code ModelBuildEventListener.buildNoModel}，
 *       它的 {@code convertToJavaObject(cellData, null, null, …)} 第三个参数
 *       （目标类型）传的是 null ⇒ **所有单元格都转成 null**，
 *       表现是「读到了行，但每格都是空的」。</li>
 *   <li><b>必须显式 {@code headRowNumber(0)}</b>：
 *       默认把第 1 行当表头消费掉，而我们要把表头也拿到手里
 *       （表头是运行时才知道的，不能用 head 绑定），
 *       所以让它把第 1 行也当数据返回，由本类自己取首行当表头。</li>
 *   <li><b>行类型是 {@code Map<Integer, Object>} 而不是 {@code Map<Integer, String>}</b>：
 *       声明成 String 只是编译期的事，运行时值可能是 String / BigDecimal / Boolean，
 *       按 String 取会抛 ClassCastException。</li>
 * </ol>
 *
 * <p><b>实现放在 infrastructure</b>：Excel 是文件格式，是技术细节。
 * 领域层与接口层只认 {@link CrmExcelReaderPort} 这个端口（规范 R1/R3）。
 */
@Slf4j
@Component("crmExcelReader")
public class CrmExcelReaderImpl implements CrmExcelReaderPort {

    /** 一次读一页的行数 */
    private static final int PAGE_SIZE = 100;

    /** 允许的最大数据行数：超过就报错，不给「截断」的机会 */
    public static final int MAX_ROWS = 3000;

    @Override
    public CrmExcelTable read(InputStream inputStream) {
        List<Map<Integer, Object>> rawRows = new ArrayList<>();
        try {
            FastExcel.read(inputStream, new PageReadListener<Map<Integer, Object>>(rawRows::addAll, PAGE_SIZE))
                    .readDefaultReturn(ReadDefaultReturnEnum.STRING)
                    .headRowNumber(0)
                    .sheet()
                    .doRead();
        } catch (Exception e) {
            log.warn("读取 Excel 失败", e);
            throw new ServiceException("文件解析失败，请确认是 xls 或 xlsx 格式且未损坏");
        }
        if (rawRows.isEmpty()) {
            return new CrmExcelTable(List.of(), List.of());
        }
        List<String> header = toHeader(rawRows.get(0));
        List<List<String>> rows = new ArrayList<>();
        for (int i = 1; i < rawRows.size(); i++) {
            List<String> row = toRow(rawRows.get(i), header.size());
            // 全空行直接跳过：Excel 里用户常按一下回车就多一行，
            // 那一行不该被算成「异常数据」，否则用户会看到一条莫名其妙的报错
            if (isBlankRow(row)) {
                continue;
            }
            rows.add(row);
        }
        if (rows.size() > MAX_ROWS) {
            throw new ServiceException("最多支持导入 " + MAX_ROWS + " 条数据，当前文件有 " + rows.size() + " 条");
        }
        log.info("Excel 读取完成：表头 {} 列，数据 {} 行", header.size(), rows.size());
        return new CrmExcelTable(header, rows);
    }

    /** 表头行 → 字符串列表（按列下标，空单元格补 null） */
    private List<String> toHeader(Map<Integer, Object> raw) {
        int size = raw.keySet().stream().mapToInt(Integer::intValue).max().orElse(-1) + 1;
        List<String> header = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            header.add(toText(raw.get(i)));
        }
        return header;
    }

    /** 数据行 → 字符串列表 */
    private List<String> toRow(Map<Integer, Object> raw, int size) {
        List<String> row = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            row.add(toText(raw.get(i)));
        }
        return row;
    }

    /**
     * 单元格值 → 文本。
     *
     * <p>20261102-chenweihua：数字单元格要**去掉多余的零与科学计数法** ——
     * Excel 里把手机号存成数字时读出来是 {@code 1.3900139E10}，
     * 直接 toString 会让「手机号格式不正确」这条校验永远触发。
     */
    private String toText(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof BigDecimal number) {
            return number.stripTrailingZeros().toPlainString();
        }
        if (value instanceof Double number) {
            return BigDecimal.valueOf(number).stripTrailingZeros().toPlainString();
        }
        if (value instanceof Float number) {
            return BigDecimal.valueOf(number.doubleValue()).stripTrailingZeros().toPlainString();
        }
        String text = String.valueOf(value);
        return text.isEmpty() ? null : text.trim();
    }

    /** 是否整行都是空 */
    private static boolean isBlankRow(List<String> row) {
        for (String cell : row) {
            if (cell != null && !cell.isEmpty()) {
                return false;
            }
        }
        return true;
    }
}
