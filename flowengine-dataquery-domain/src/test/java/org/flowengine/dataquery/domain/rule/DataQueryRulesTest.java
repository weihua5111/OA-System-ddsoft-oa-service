package org.flowengine.dataquery.domain.rule;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.dataquery.domain.constant.DataQueryCodes;
import org.flowengine.dataquery.domain.entity.DataQueryConfig;
import org.flowengine.dataquery.domain.entity.DataQueryRow;
import org.flowengine.dataquery.domain.value.ColumnDef;
import org.flowengine.dataquery.domain.value.QueryCondition;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 数据查询领域规则单元测试（dataquery 域首批）。
 *
 * <p>锁住全部安全闸门与归一化口径：match_key 的 trim+小写+不可见分隔符、
 * 列下标白名单（不信任客户端列名）、条件全覆盖、单条件 500 字符上限、
 * match_key 600 字符索引上限、数据行 1 万行上限、配置校验的文案与顺序。
 * 这些校验看似冗余也可能是安全闸门，一律原样锁定。
 */
@Tag("dev")
@Tag("local")
class DataQueryRulesTest {

    private static final String SEP = String.valueOf((char) 1);

    private static ServiceException expect(Runnable call) {
        return assertThrows(ServiceException.class, call::run);
    }

    private static List<List<String>> table() {
        return List.of(
                List.of("姓名", "工号"),
                List.of("张三", "A1"),
                List.of("李四", "A2"));
    }

    // ==================== 归一化与拼键 ====================

    @Test
    void 归一化_null落空串_trim转小写() {
        assertEquals("", DataQueryRules.normalize(null));
        assertEquals("abc123", DataQueryRules.normalize("  ABC123  "));
    }

    @Test
    void 归一化_注入串原样保留只作等值文本() {
        String injection = "'; DROP TABLE fe_data_query;--";
        assertEquals(injection.toLowerCase(), DataQueryRules.normalize(injection));
    }

    @Test
    void 拼键_按查询列顺序取值_缺失列落空段() {
        List<ColumnDef> columns = List.of(ColumnDef.of(1, "工号"), ColumnDef.of(5, "缺失"));
        assertEquals("a1" + SEP, DataQueryRules.buildMatchKey(Map.of("1", " A1 "), columns));
    }

    @Test
    void 拼键_分隔符防止AB加C与A加BC碰撞() {
        List<ColumnDef> columns = List.of(ColumnDef.of(0, "甲"), ColumnDef.of(1, "乙"));
        String left = DataQueryRules.buildMatchKey(Map.of("0", "AB", "1", "C"), columns);
        String right = DataQueryRules.buildMatchKey(Map.of("0", "A", "1", "BC"), columns);
        assertEquals("ab" + SEP + "c", left);
        assertEquals("a" + SEP + "bc", right);
        assertFalse(left.equals(right));
    }

    @Test
    void 拼键_空查询列落空串() {
        assertEquals("", DataQueryRules.buildMatchKey(Map.of("0", "x"), List.of()));
    }

    // ==================== 表头解析 ====================

    @Test
    void 表头_null与非正行号拒绝() {
        assertEquals("表头行必须是大于 0 的行号",
                expect(() -> DataQueryRules.parseHeader(table(), null)).getMessage());
        assertEquals("表头行必须是大于 0 的行号",
                expect(() -> DataQueryRules.parseHeader(table(), 0)).getMessage());
    }

    @Test
    void 表头_超出范围文案含实际行数() {
        assertEquals("表头行（第 5 行）超出表格范围，表格共 3 行",
                expect(() -> DataQueryRules.parseHeader(table(), 5)).getMessage());
        assertEquals("表头行（第 1 行）超出表格范围，表格共 0 行",
                expect(() -> DataQueryRules.parseHeader(null, 1)).getMessage());
    }

    @Test
    void 表头_空列名不收录_物理下标保留() {
        List<List<String>> rows = List.of(List.of("姓名", " ", "工号"));
        List<ColumnDef> columns = DataQueryRules.parseHeader(rows, 1);
        assertEquals(2, columns.size());
        assertEquals(0, columns.get(0).getIdx());
        assertEquals(2, columns.get(1).getIdx());
        assertEquals("工号", columns.get(1).getName());
    }

    @Test
    void 表头_全空列名拒绝() {
        assertEquals("表头行（第 1 行）没有读到任何列名，请确认表头行设置",
                expect(() -> DataQueryRules.parseHeader(List.of(List.of("", " ")), 1)).getMessage());
    }

    // ==================== 行数据构建 ====================

    @Test
    void 建行_开始行非法与空表拒绝() {
        List<ColumnDef> columns = DataQueryRules.parseHeader(table(), 1);
        assertEquals("开始行必须是大于 0 的行号",
                expect(() -> DataQueryRules.buildRows(table(), columns, null, columns)).getMessage());
        assertEquals("表格没有读到任何内容",
                expect(() -> DataQueryRules.buildRows(List.of(), columns, 1, columns)).getMessage());
        assertEquals("开始行（第 5 行）超出表格范围，表格共 3 行",
                expect(() -> DataQueryRules.buildRows(table(), columns, 5, columns)).getMessage());
    }

    @Test
    void 建行_超1万行拒绝() {
        List<List<String>> big = new ArrayList<>();
        big.add(List.of("姓名"));
        for (int i = 0; i < 10001; i++) {
            big.add(List.of("行" + i));
        }
        List<ColumnDef> columns = DataQueryRules.parseHeader(big, 1);
        assertEquals("自第 2 行起共 10001 行，超过上限 10000 行，请拆分表格后再上传",
                expect(() -> DataQueryRules.buildRows(big, columns, 2, columns)).getMessage());
    }

    @Test
    void 建行_全空行跳过_行号保留原表行号() {
        List<List<String>> rows = List.of(
                List.of("姓名", "工号"),
                List.of("", ""),
                List.of("张三", "A1"));
        List<ColumnDef> columns = DataQueryRules.parseHeader(rows, 1);
        List<DataQueryRow> built = DataQueryRules.buildRows(rows, columns, 2, List.of(ColumnDef.of(0, "姓名")));
        assertEquals(1, built.size());
        assertEquals(3, built.get(0).getRowNo());
        assertEquals("张三", built.get(0).getMatchKey());
        assertEquals("A1", built.get(0).getVals().get("1"));
    }

    @Test
    void 建行_match_key超600字符按行号拦截() {
        List<List<String>> rows = List.of(List.of("姓名"), List.of("x".repeat(601)));
        List<ColumnDef> columns = DataQueryRules.parseHeader(rows, 1);
        assertEquals("表格第 2 行的查询列取值合计 601 个字符，超过索引上限 600 个字符；请减少查询列或缩短该行取值后重新上传",
                expect(() -> DataQueryRules.buildRows(rows, columns, 2, columns)).getMessage());
    }

    @Test
    void 建行_全空数据拒绝() {
        List<List<String>> rows = List.of(List.of("姓名"), List.of(" "));
        List<ColumnDef> columns = DataQueryRules.parseHeader(rows, 1);
        assertEquals("自第 2 行起没有读到任何数据",
                expect(() -> DataQueryRules.buildRows(rows, columns, 2, columns)).getMessage());
    }

    // ==================== 列下标白名单 ====================

    @Test
    void 列解析_空选择拒绝() {
        List<ColumnDef> known = List.of(ColumnDef.of(0, "姓名"));
        assertEquals("请至少选择一个结果列",
                expect(() -> DataQueryRules.resolveColumns(known, null, "结果列")).getMessage());
        assertEquals("请至少选择一个查询列",
                expect(() -> DataQueryRules.resolveColumns(known, List.of(), "查询列")).getMessage());
    }

    @Test
    void 列解析_去重保序_名称按已知列回填() {
        List<ColumnDef> known = List.of(ColumnDef.of(0, "姓名"), ColumnDef.of(1, "工号"));
        List<ColumnDef> resolved = DataQueryRules.resolveColumns(known, List.of(1, 0, 1), "结果列");
        assertEquals(2, resolved.size());
        assertEquals(1, resolved.get(0).getIdx());
        assertEquals("工号", resolved.get(0).getName());
        assertEquals(0, resolved.get(1).getIdx());
    }

    @Test
    void 列解析_未知下标按列字母拦截() {
        List<ColumnDef> known = List.of(ColumnDef.of(0, "姓名"));
        assertEquals("所选查询列（CV 列）在表格中不存在，请重新上传表格",
                expect(() -> DataQueryRules.resolveColumns(known, List.of(99), "查询列")).getMessage());
    }

    @Test
    void 列解析_null下标跳过_全null仍拒绝() {
        List<ColumnDef> known = List.of(ColumnDef.of(0, "姓名"));
        List<Integer> withNull = new ArrayList<>();
        withNull.add(null);
        withNull.add(0);
        assertEquals(1, DataQueryRules.resolveColumns(known, withNull, "结果列").size());
        List<Integer> allNull = new ArrayList<>();
        allNull.add(null);
        assertEquals("请至少选择一个结果列",
                expect(() -> DataQueryRules.resolveColumns(known, allNull, "结果列")).getMessage());
    }

    // ==================== 配置校验顺序与文案 ====================

    private static DataQueryConfig validConfig() {
        DataQueryConfig config = new DataQueryConfig();
        config.setSysName("员工查询")
                .setHeaderRow(1)
                .setStartRow(2)
                .setQueryLimit(5)
                .setResultColumns(new ArrayList<>(List.of(ColumnDef.of(0, "姓名"))))
                .setQueryColumns(new ArrayList<>(List.of(ColumnDef.of(0, "姓名"))));
        return config;
    }

    @Test
    void 配置校验_合法放行_次数null落0() {
        DataQueryConfig config = validConfig().setQueryLimit(null);
        DataQueryRules.validateConfig(config);
        assertEquals(0, config.getQueryLimit());
    }

    @Test
    void 配置校验_名称空白先于超长() {
        assertEquals("系统名称不能为空",
                expect(() -> DataQueryRules.validateConfig(validConfig().setSysName("  "))).getMessage());
        assertEquals("系统名称不能超过 50 个字符",
                expect(() -> DataQueryRules.validateConfig(validConfig().setSysName("x".repeat(51)))).getMessage());
    }

    @Test
    void 配置校验_提示与logo超长文案() {
        assertEquals("提示文字不能超过 500 个字符",
                expect(() -> DataQueryRules.validateConfig(validConfig().setPromptText("x".repeat(501)))).getMessage());
        assertEquals("logo 地址过长",
                expect(() -> DataQueryRules.validateConfig(validConfig().setLogoUrl("x".repeat(501)))).getMessage());
    }

    @Test
    void 配置校验_行号非法与顺序文案() {
        assertEquals("表头行必须是大于 0 的行号",
                expect(() -> DataQueryRules.validateConfig(validConfig().setHeaderRow(0))).getMessage());
        assertEquals("开始行必须是大于 0 的行号",
                expect(() -> DataQueryRules.validateConfig(validConfig().setStartRow(null))).getMessage());
        assertEquals("开始行必须大于表头行（表头行 2，开始行 2）",
                expect(() -> DataQueryRules.validateConfig(validConfig().setHeaderRow(2).setStartRow(2))).getMessage());
    }

    @Test
    void 配置校验_负次数与缺列文案() {
        assertEquals("查询次数不能为负数（0 表示不限）",
                expect(() -> DataQueryRules.validateConfig(validConfig().setQueryLimit(-1))).getMessage());
        assertEquals("请至少选择一个结果列",
                expect(() -> DataQueryRules.validateConfig(validConfig().setResultColumns(new ArrayList<>()))).getMessage());
        assertEquals("请至少选择一个查询列",
                expect(() -> DataQueryRules.validateConfig(validConfig().setQueryColumns(null))).getMessage());
    }

    // ==================== 过期与剩余 ====================

    @Test
    void 过期_null不限_同一刻不算过期() {
        LocalDateTime deadline = LocalDateTime.of(2026, 11, 30, 12, 0, 59);
        assertFalse(DataQueryRules.isExpired(null, deadline));
        assertFalse(DataQueryRules.isExpired(deadline, deadline));
        assertTrue(DataQueryRules.isExpired(deadline, deadline.plusNanos(1)));
    }

    @Test
    void 剩余_不限返回null_用尽钳到0() {
        assertNull(DataQueryRules.remaining(null, 0));
        assertNull(DataQueryRules.remaining(0, 0));
        assertNull(DataQueryRules.remaining(-1, 0));
        assertEquals(3, DataQueryRules.remaining(5, 2));
        assertEquals(0, DataQueryRules.remaining(5, 9));
    }

    // ==================== 条件全覆盖 ====================

    @Test
    void 条件_null与空拒绝() {
        List<ColumnDef> columns = List.of(ColumnDef.of(0, "姓名"));
        assertEquals("请填写全部查询条件",
                expect(() -> DataQueryRules.normalizeConditions(columns, null)).getMessage());
        assertEquals("请填写全部查询条件",
                expect(() -> DataQueryRules.normalizeConditions(columns, List.of())).getMessage());
    }

    @Test
    void 条件_按查询列排序_trim不转小写() {
        List<ColumnDef> columns = List.of(ColumnDef.of(0, "姓名"), ColumnDef.of(1, "工号"));
        List<QueryCondition> ordered = DataQueryRules.normalizeConditions(columns,
                List.of(new QueryCondition(1, " A1 "), new QueryCondition(0, " 张三 ")));
        assertEquals(0, ordered.get(0).getIdx());
        assertEquals("张三", ordered.get(0).getValue());
        assertEquals(1, ordered.get(1).getIdx());
        assertEquals("A1", ordered.get(1).getValue());
    }

    @Test
    void 条件_缺列文案含列名与字母_顿号连接() {
        List<ColumnDef> columns = List.of(ColumnDef.of(0, "姓名"), ColumnDef.of(1, "工号"));
        // 只提交无关下标，两列都缺，验证顿号连接与列名+字母格式
        assertEquals("请填写全部查询条件，缺少：姓名(A)、工号(B)",
                expect(() -> DataQueryRules.normalizeConditions(columns,
                        List.of(new QueryCondition(99, "无关")))).getMessage());
        assertEquals("请填写全部查询条件，缺少：工号(B)",
                expect(() -> DataQueryRules.normalizeConditions(columns,
                        List.of(new QueryCondition(0, "张三")))).getMessage());
    }

    @Test
    void 条件_空白值视为缺_多余下标忽略_null元素跳过() {
        List<ColumnDef> columns = List.of(ColumnDef.of(0, "姓名"));
        assertEquals("请填写全部查询条件，缺少：姓名(A)",
                expect(() -> DataQueryRules.normalizeConditions(columns,
                        List.of(new QueryCondition(0, "  ")))).getMessage());
        List<QueryCondition> withExtra = new ArrayList<>();
        withExtra.add(null);
        withExtra.add(new QueryCondition(null, "x"));
        withExtra.add(new QueryCondition(99, "多余"));
        withExtra.add(new QueryCondition(0, "张三"));
        List<QueryCondition> ordered = DataQueryRules.normalizeConditions(columns, withExtra);
        assertEquals(1, ordered.size());
        assertEquals("张三", ordered.get(0).getValue());
    }

    // ==================== 预览统计与样例 ====================

    @Test
    void 统计_跳过全空行_非法入参落0() {
        List<List<String>> rows = List.of(List.of("姓名"), List.of(" "), List.of("张三"));
        List<ColumnDef> columns = DataQueryRules.parseHeader(rows, 1);
        assertEquals(1, DataQueryRules.countDataRows(rows, columns, 2));
        assertEquals(0, DataQueryRules.countDataRows(null, columns, 2));
        assertEquals(0, DataQueryRules.countDataRows(rows, columns, 0));
        assertEquals(0, DataQueryRules.countDataRows(rows, columns, 9));
    }

    @Test
    void 样例_上限截断_与统计同一跳空口径() {
        List<List<String>> rows = List.of(List.of("姓名"), List.of(""), List.of("张三"), List.of("李四"), List.of("王五"));
        List<ColumnDef> columns = DataQueryRules.parseHeader(rows, 1);
        assertEquals(List.of(List.of("张三"), List.of("李四")), DataQueryRules.sampleRows(rows, columns, 2, 2));
        assertTrue(DataQueryRules.sampleRows(null, columns, 2, 2).isEmpty());
    }

    // ==================== 入口校验（自应用服务收进） ====================

    @Test
    void 预览行号_表头行先于开始行() {
        assertEquals("请填写表头行",
                expect(() -> DataQueryRules.requirePreviewRows(null, null)).getMessage());
        assertEquals("请填写开始行",
                expect(() -> DataQueryRules.requirePreviewRows(1, null)).getMessage());
        DataQueryRules.requirePreviewRows(1, 2);
    }

    @Test
    void 行序_开始行必须大于表头行() {
        assertEquals("开始行必须大于表头行（表头行 2，开始行 1）",
                expect(() -> DataQueryRules.requireStartAfterHeader(2, 1)).getMessage());
        DataQueryRules.requireStartAfterHeader(1, 2);
    }

    @Test
    void 上传_null与空文件拒绝() {
        assertEquals("请上传电子表格", expect(() -> DataQueryRules.requireUploadContent(null)).getMessage());
        assertEquals("请上传电子表格", expect(() -> DataQueryRules.requireUploadContent(new byte[0])).getMessage());
        DataQueryRules.requireUploadContent(new byte[]{1});
    }

    @Test
    void 保存行号_必填合并文案先于顺序() {
        assertEquals("请填写表头行与开始行",
                expect(() -> DataQueryRules.requireRowSettings(null, 2)).getMessage());
        assertEquals("请填写表头行与开始行",
                expect(() -> DataQueryRules.requireRowSettings(2, null)).getMessage());
        assertEquals("开始行必须大于表头行（表头行 2，开始行 2）",
                expect(() -> DataQueryRules.requireRowSettings(2, 2)).getMessage());
        DataQueryRules.requireRowSettings(1, 2);
    }

    @Test
    void 状态白名单_只认1与0() {
        DataQueryRules.requireValidStatus("1");
        DataQueryRules.requireValidStatus("0");
        assertEquals("启用状态只能是 1（启用）或 0（停用）",
                expect(() -> DataQueryRules.requireValidStatus("2")).getMessage());
        assertEquals("启用状态只能是 1（启用）或 0（停用）",
                expect(() -> DataQueryRules.requireValidStatus(null)).getMessage());
    }

    @Test
    void 条件长度_null放行_500放行_501拒绝() {
        DataQueryRules.requireConditionLengths(null);
        DataQueryRules.requireConditionLengths(List.of(new QueryCondition(0, "x".repeat(500))));
        DataQueryRules.requireConditionLengths(List.of(new QueryCondition(0, null)));
        assertEquals("查询条件内容过长（单个条件最多 500 个字符）",
                expect(() -> DataQueryRules.requireConditionLengths(
                        List.of(new QueryCondition(0, "x".repeat(501))))).getMessage());
    }

    @Test
    void 条件拼键_与入库拼键口径一致() {
        List<QueryCondition> ordered = List.of(new QueryCondition(1, "A1"), new QueryCondition(0, "张三"));
        String key = DataQueryRules.matchKeyOfConditions(ordered);
        assertEquals("a1" + SEP + "张三", key);
        assertEquals(DataQueryRules.buildMatchKey(Map.of("1", "A1", "0", "张三"),
                List.of(ColumnDef.of(1, ""), ColumnDef.of(0, ""))), key);
    }

    @Test
    void 投影_按结果列顺序_缺失值落空串() {
        DataQueryRow row = new DataQueryRow().setVals(new java.util.LinkedHashMap<>(Map.of("0", "张三", "1", "A1")));
        List<List<String>> projected = DataQueryRules.projectRows(List.of(row),
                List.of(ColumnDef.of(1, "工号"), ColumnDef.of(5, "缺失")));
        assertEquals(List.of(List.of("A1", "")), projected);
    }

    @Test
    void 短码_空白拒绝_trim后返回() {
        assertEquals("查询链接无效", expect(() -> DataQueryRules.resolveAccessCode(null)).getMessage());
        assertEquals("查询链接无效", expect(() -> DataQueryRules.resolveAccessCode("  ")).getMessage());
        assertEquals("abc", DataQueryRules.resolveAccessCode(" abc "));
    }
}