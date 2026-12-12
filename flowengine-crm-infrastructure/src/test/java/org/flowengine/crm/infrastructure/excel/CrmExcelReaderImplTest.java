package org.flowengine.crm.infrastructure.excel;

import cn.idev.excel.FastExcel;
import cn.idev.excel.support.ExcelTypeEnum;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.crm.domain.imports.CrmExcelReaderPort.CrmExcelTable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@link CrmExcelReaderImpl} 行为锁定（BP-06，内存构造 xlsx fixture，不依赖外部文件）。
 *
 * <p>钉死：首行当表头（headRowNumber(0) 口径）、全空行跳过、空单元格补 null、
 * 数字单元格去科学计数法/多余零、空文件返回双空表、超 3000 行报错不截断、
 * 损坏文件与纯文本垃圾统一翻译为 ServiceException（读取前校验 ZIP/OLE2 魔数）。
 */
@DisplayName("CrmExcelReaderImpl Excel 解析行为")
@Tag("dev")
@Tag("local")
class CrmExcelReaderImplTest {

    private final CrmExcelReaderImpl reader = new CrmExcelReaderImpl();

    /** 内存构造 xlsx：无表头模型，首行也是数据（与读侧 headRowNumber(0) 对应） */
    private static byte[] xlsx(List<List<Object>> rows) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        FastExcel.write(out).sheet().doWrite(rows);
        return out.toByteArray();
    }

    private static List<Object> row(Object... cells) {
        return List.of(cells);
    }

    @Test
    @DisplayName("正常解析：首行当表头，其余为数据行，列顺序保持")
    void 首行表头与数据行() {
        byte[] file = xlsx(List.of(
                row("姓名", "手机号"),
                row("张三", "13900139000"),
                row("李四", "13800138000")));

        CrmExcelTable table = reader.read(new ByteArrayInputStream(file));

        assertThat(table.header()).containsExactly("姓名", "手机号");
        assertThat(table.rows()).containsExactly(
                List.of("张三", "13900139000"),
                List.of("李四", "13800138000"));
    }

    @Test
    @DisplayName("数字单元格：手机号去科学计数法，小数去多余零（1.50→1.5，100.0→100）")
    void 数字单元格文本化() {
        List<Object> numericRow = new ArrayList<>();
        numericRow.add(13900139000D);
        numericRow.add(new java.math.BigDecimal("1.50"));
        numericRow.add(100.0D);
        byte[] file = xlsx(List.of(row("手机号", "金额", "整数"), numericRow));

        CrmExcelTable table = reader.read(new ByteArrayInputStream(file));

        assertThat(table.rows()).hasSize(1);
        assertThat(table.rows().get(0)).containsExactly("13900139000", "1.5", "100");
    }

    @Test
    @DisplayName("全空行跳过：null 行与空白字符串行都不算数据；空单元格补 null 保持列形")
    void 全空行跳过与补null() {
        List<Object> blankRow = new ArrayList<>();
        blankRow.add(null);
        blankRow.add(null);
        List<Object> whitespaceRow = new ArrayList<>();
        whitespaceRow.add("  ");
        whitespaceRow.add("");
        List<Object> partialRow = new ArrayList<>();
        partialRow.add("张三");
        partialRow.add(null);
        byte[] file = xlsx(List.of(
                row("姓名", "手机号"),
                blankRow,
                whitespaceRow,
                partialRow));

        CrmExcelTable table = reader.read(new ByteArrayInputStream(file));

        assertThat(table.header()).containsExactly("姓名", "手机号");
        assertThat(table.rows()).hasSize(1);
        List<String> only = table.rows().get(0);
        assertThat(only).hasSize(2);
        assertThat(only.get(0)).isEqualTo("张三");
        assertThat(only.get(1)).isNull();
    }

    @Test
    @DisplayName("空文件：返回双空表（header/rows 都是空集，不是 null）")
    void 空文件双空表() {
        byte[] file = xlsx(List.of());

        CrmExcelTable table = reader.read(new ByteArrayInputStream(file));

        assertThat(table.header()).isEmpty();
        assertThat(table.rows()).isEmpty();
    }

    @Test
    @DisplayName("只有表头没有数据行：header 保留，rows 为空集")
    void 仅表头() {
        byte[] file = xlsx(List.of(row("姓名", "手机号")));

        CrmExcelTable table = reader.read(new ByteArrayInputStream(file));

        assertThat(table.header()).containsExactly("姓名", "手机号");
        assertThat(table.rows()).isEmpty();
    }

    @Test
    @DisplayName("超过 3000 行：抛 ServiceException 报实际行数，不静默截断；恰好 3000 行放行")
    void 行数上限口径() {
        List<List<Object>> tooMany = new ArrayList<>();
        tooMany.add(row("姓名"));
        for (int i = 0; i < 3001; i++) {
            tooMany.add(row("用户" + i));
        }
        byte[] file = xlsx(tooMany);
        assertThatThrownBy(() -> reader.read(new ByteArrayInputStream(file)))
                .isInstanceOf(ServiceException.class)
                .hasMessageContaining("最多支持导入 3000 条数据")
                .hasMessageContaining("3001");

        List<List<Object>> exact = new ArrayList<>();
        exact.add(row("姓名"));
        for (int i = 0; i < 3000; i++) {
            exact.add(row("用户" + i));
        }
        assertThat(reader.read(new ByteArrayInputStream(xlsx(exact))).rows()).hasSize(3000);
    }

    @Test
    @DisplayName("损坏文件（截断的 xlsx）：统一翻译为 ServiceException（固定文案），不泄漏底层异常")
    void 损坏文件翻译() {
        byte[] valid = xlsx(List.of(row("姓名"), row("张三")));
        byte[] truncated = java.util.Arrays.copyOf(valid, valid.length / 2);

        assertThatThrownBy(() -> reader.read(new ByteArrayInputStream(truncated)))
                .isInstanceOf(ServiceException.class)
                .hasMessage("文件解析失败，请确认是 xls 或 xlsx 格式且未损坏");
    }

    @Test
    @DisplayName("纯文本垃圾：魔数校验拒绝，翻译为 ServiceException（固定文案），不再被当 CSV 静默解析")
    void 纯文本垃圾翻译() {
        byte[] garbage = "this is not an excel file".getBytes(StandardCharsets.UTF_8);

        assertThatThrownBy(() -> reader.read(new ByteArrayInputStream(garbage)))
                .isInstanceOf(ServiceException.class)
                .hasMessage("文件解析失败，请确认是 xls 或 xlsx 格式且未损坏");
    }

    @Test
    @DisplayName("空流/不足魔数长度的短流：同样翻译为 ServiceException，不静默返回空表")
    void 空流与短流翻译() {
        assertThatThrownBy(() -> reader.read(new ByteArrayInputStream(new byte[0])))
                .isInstanceOf(ServiceException.class)
                .hasMessage("文件解析失败，请确认是 xls 或 xlsx 格式且未损坏");
        assertThatThrownBy(() -> reader.read(new ByteArrayInputStream(new byte[]{0x50, 0x4B})))
                .isInstanceOf(ServiceException.class)
                .hasMessage("文件解析失败，请确认是 xls 或 xlsx 格式且未损坏");
    }

    @Test
    @DisplayName("xls（OLE2 魔数）：魔数放行后正常解析，首行当表头")
    void xls正常解析() {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        FastExcel.write(out).excelType(ExcelTypeEnum.XLS).sheet()
                .doWrite(List.of(row("姓名"), row("张三")));

        CrmExcelTable table = reader.read(new ByteArrayInputStream(out.toByteArray()));

        assertThat(table.header()).containsExactly("姓名");
        assertThat(table.rows()).containsExactly(List.of("张三"));
    }

    @Test
    @DisplayName("文本单元格：首尾空白被 trim；表头列数按最大列下标补齐")
    void 文本trim与表头补齐() {
        List<Object> header = new ArrayList<>();
        header.add("姓名");
        header.add(null);
        header.add("手机号");
        byte[] file = xlsx(List.of(header, row(" 张三 ", "x", " 139 ")));

        CrmExcelTable table = reader.read(new ByteArrayInputStream(file));

        assertThat(table.header()).hasSize(3);
        assertThat(table.header().get(0)).isEqualTo("姓名");
        assertThat(table.header().get(1)).isNull();
        assertThat(table.header().get(2)).isEqualTo("手机号");
        assertThat(table.rows().get(0)).containsExactly("张三", "x", "139");
    }
}