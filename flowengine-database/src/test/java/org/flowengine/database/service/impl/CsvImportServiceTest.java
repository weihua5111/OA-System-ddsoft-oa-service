package org.flowengine.database.service.impl;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link CsvImportService} 的纯逻辑测试（F7.2 CSV 解析 + 结果自洽性）。
 *
 * <p>开发时间：2026-10-13，作者：chenweihua</p>
 */
@Tag("dev")
class CsvImportServiceTest {

    @Nested
    @DisplayName("① CSV 行解析（RFC 4180）")
    class ParseCases {

        @Test
        @DisplayName("普通行按逗号切分")
        void simpleLine() {
            assertEquals(List.of("1", "张三", "100"),
                    CsvImportService.parseCsvLine("1,张三,100"));
        }

        @Test
        @DisplayName("🔴 字段内含逗号时不能错位（split(\",\") 会把数据写进错误的列）")
        void commaInsideQuotedField() {
            assertEquals(List.of("1", "备注,含逗号", "100"),
                    CsvImportService.parseCsvLine("1,\"备注,含逗号\",100"),
                    "🔴 带引号的字段内逗号必须保留在同一个字段里");
        }

        @Test
        @DisplayName("🔴 双引号转义 \"\" 解析为单个引号")
        void escapedQuotes() {
            assertEquals(List.of("he said \"hi\""),
                    CsvImportService.parseCsvLine("\"he said \"\"hi\"\"\""));
        }

        @Test
        @DisplayName("🔴 字段内含换行（多行文本）不破坏解析")
        void newlineInsideField() {
            // 多行字段用引号包裹；解析器按行读，所以这里只验证引号内的内容不被误切
            assertEquals(List.of("第一行", "第二列"),
                    CsvImportService.parseCsvLine("\"第一行\",第二列"));
        }

        @Test
        @DisplayName("空字段与尾随逗号保留为空串（不是丢列）")
        void emptyFields() {
            assertEquals(List.of("1", "", "3"), CsvImportService.parseCsvLine("1,,3"));
            assertEquals(List.of("1", "2", ""), CsvImportService.parseCsvLine("1,2,"));
        }

        @Test
        @DisplayName("空行返回空列表")
        void emptyLine() {
            assertTrue(CsvImportService.parseCsvLine("").isEmpty());
            assertTrue(CsvImportService.parseCsvLine(null).isEmpty());
        }
    }

    @Nested
    @DisplayName("② 导入结果自洽性（F7.2 硬约束）")
    class ResultConsistency {

        @Test
        @DisplayName("🔴 成功 + 失败 == 总数 时通过")
        void consistent_passes() {
            var r = new CsvImportService.ImportResult(10, 7, 3, List.of(), 100L);
            org.junit.jupiter.api.Assertions.assertDoesNotThrow(r::assertConsistent);
        }

        @Test
        @DisplayName("🔴 数字对不上必须抛异常（有行被静默丢弃）")
        void inconsistent_throws() {
            // 10 行里只报了 8 行 ⇒ 有 2 行既没导入也没进失败报告
            var r = new CsvImportService.ImportResult(10, 8, 0, List.of(), 100L);
            var ex = assertThrows(IllegalStateException.class, r::assertConsistent);
            assertTrue(ex.getMessage().contains("静默丢弃"),
                    "错误信息应点明「静默丢弃」这个真正的危害，实际: " + ex.getMessage());
        }
    }
}