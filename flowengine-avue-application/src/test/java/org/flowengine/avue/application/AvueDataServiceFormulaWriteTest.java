package org.flowengine.avue.application;

import org.flowengine.avue.application.formula.FormulaColumn;
import org.flowengine.avue.application.summary.SummaryColumn;
import org.flowengine.avue.application.support.AvueInstanceColumnService;
import org.flowengine.avue.application.support.AvueSubmitHook;
import org.flowengine.avue.application.support.AvueTableMetaService;
import org.flowengine.avue.domain.model.entity.FeAvueBinding;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.form.infrastructure.persistence.po.FrmFieldMetaPO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * G4 公式/汇总在数据服务层的接线单测。
 * <p>
 * 意图：钉死 G4 三条写链路契约（与引擎纯函数单测区分，本类只验证接线行为）——
 * ①新增/导入：物化公式列由表达式重算覆写后落库，非物化公式列从提交数据剔除；
 * ②编辑：提交携带公式列才重算（防止行内局部更新把物化列算成空），否则保留库值；
 * ③分页：物理列汇总走全量 SQL，公式列汇总退化为当前页内存聚合，随页面返回。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class AvueDataServiceFormulaWriteTest {

    @Mock
    private AvueBindingService bindingService;
    @Mock
    private AvueTableMetaService tableMetaService;
    @Mock
    private AvueInstanceColumnService instanceColumnService;
    @Mock
    private JdbcTemplate jdbcTemplate;
    @Mock
    private List<AvueSubmitHook> submitHooks;
    @Mock
    private FormulaConfigService formulaConfigService;

    @InjectMocks
    private AvueDataService service;

    private MockedStatic<LoginHelper> loginHelper;

    @BeforeEach
    void mockLogin() {
        loginHelper = mockStatic(LoginHelper.class);
        loginHelper.when(LoginHelper::getUserIdStr).thenReturn("U1");
        loginHelper.when(LoginHelper::getDeptId).thenReturn(10L);
    }

    @AfterEach
    void closeLogin() {
        loginHelper.close();
    }

    private static FrmFieldMetaPO meta(String fieldName, String dbType) {
        FrmFieldMetaPO m = new FrmFieldMetaPO();
        m.setTableId(1L);
        m.setFieldName(fieldName);
        m.setDbColumn("f_" + fieldName);
        m.setDbComment(fieldName);
        m.setDbType(dbType);
        m.setDbLength(255);
        m.setDbDecimal(0);
        m.setNullable((short) 1);
        m.setWidgetType("input");
        return m;
    }

    private AvueTableMetaService.TableMeta metaWith(List<org.flowengine.form.domain.model.formdata.FieldMeta> fields) {
        return new AvueTableMetaService.TableMeta("fe_frm_fd_1_v1", "fd_1", 1, fields);
    }

    private FeAvueBinding crudBinding() {
        return new FeAvueBinding().setConfigId("cfg1").setBindType("form")
                .setFormKey("fd_1").setFormVersion(1).setAddBehavior("crud");
    }

    private void bind(AvueTableMetaService.TableMeta meta) {
        when(bindingService.resolve("cfg1")).thenReturn(crudBinding());
        when(tableMetaService.resolve("fd_1", 1)).thenReturn(meta);
    }

    private FormulaConfigService.RuntimeConfig runtime(List<FormulaColumn> formulas, List<SummaryColumn> summaries) {
        return new FormulaConfigService.RuntimeConfig(formulas, summaries);
    }

    private Object[] capturedInsertArgs() {
        ArgumentCaptor<Object[]> captor = ArgumentCaptor.forClass(Object[].class);
        verify(jdbcTemplate).queryForObject(anyString(), any(Class.class), captor.capture());
        return captor.getValue();
    }

    /**
     * 可变 Map 载体：模拟 Jackson 反序列化出的 LinkedHashMap。
     * 写链路会原地剔除/覆写提交数据，必须用可变副本。
     */
    private static Map<String, Object> map(Object... kv) {
        Map<String, Object> m = new java.util.LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            m.put((String) kv[i], kv[i + 1]);
        }
        return m;
    }

    // -------------------- 新增/导入：物化写回、非物化剔除 --------------------

    @Test
    void addWritesMaterializedFormulaComputedValue() {
        AvueTableMetaService.TableMeta meta = metaWith(List.of(
                meta("name", "VARCHAR"), meta("price", "NUMERIC"), meta("quantity", "INT"), meta("amount", "INT")));
        bind(meta);
        when(formulaConfigService.resolve("cfg1")).thenReturn(runtime(
                List.of(new FormulaColumn("amount", "price*quantity", true)), List.of()));
        when(jdbcTemplate.queryForObject(anyString(), any(Class.class), any(Object[].class))).thenReturn(1L);

        service.add("cfg1", map("name", "甲", "price", 10, "quantity", 3, "amount", 999));

        // 提交里携带的 999 被重算覆写，落库参数应为 30（BigDecimal）
        Object[] args = capturedInsertArgs();
        boolean hasComputed = false;
        for (Object arg : args) {
            if (arg instanceof BigDecimal bd && bd.compareTo(new BigDecimal("30")) == 0) {
                hasComputed = true;
            }
        }
        assertTrue(hasComputed, "物化公式列应写入表达式计算结果 30，而不是客户端提交的 999");
    }

    @Test
    void addDropsNonMaterializedFormulaColumn() {
        AvueTableMetaService.TableMeta meta = metaWith(List.of(
                meta("name", "VARCHAR"), meta("amount", "INT")));
        bind(meta);
        when(formulaConfigService.resolve("cfg1")).thenReturn(runtime(
                List.of(new FormulaColumn("amount", "price*quantity", false)), List.of()));
        when(jdbcTemplate.queryForObject(anyString(), any(Class.class), any(Object[].class))).thenReturn(1L);

        service.add("cfg1", map("name", "甲", "amount", 42));

        ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);
        verify(jdbcTemplate).queryForObject(sqlCaptor.capture(), any(Class.class), any(Object[].class));
        assertFalse(sqlCaptor.getValue().contains("\"f_amount\""), "非物化公式列即使配置了物理列也不落库");
    }

    @Test
    void importRowsAppliesMaterializedFormulaPerRow() {
        AvueTableMetaService.TableMeta meta = metaWith(List.of(
                meta("name", "VARCHAR"), meta("price", "NUMERIC"), meta("quantity", "INT"), meta("amount", "INT")));
        bind(meta);
        when(formulaConfigService.resolve("cfg1")).thenReturn(runtime(
                List.of(new FormulaColumn("amount", "price*quantity", true)), List.of()));

        service.importRows("cfg1", List.of(
                map("name", "甲", "price", 10, "quantity", 3),
                map("name", "乙", "price", 20, "quantity", 4)));

        // P1-1：导入合并为一次 batchUpdate，逐行公式结果 30 / 80 都必须出现在批量参数里
        ArgumentCaptor<List<Object[]>> captor = ArgumentCaptor.forClass((Class) List.class);
        verify(jdbcTemplate).batchUpdate(anyString(), captor.capture());
        List<Object[]> batch = captor.getValue();
        assertEquals(2, batch.size());
        int computedHits = 0;
        for (Object[] args : batch) {
            for (Object arg : args) {
                if (arg instanceof BigDecimal bd
                        && (bd.compareTo(new BigDecimal("30")) == 0 || bd.compareTo(new BigDecimal("80")) == 0)) {
                    computedHits++;
                }
            }
        }
        assertEquals(2, computedHits, "每行物化公式列都应写入表达式计算结果 30 / 80");
    }

    // -------------------- 编辑：局部更新不重算、携带公式列才重算 --------------------

    @Test
    void editPartialUpdateKeepsMaterializedValue() {
        AvueTableMetaService.TableMeta meta = metaWith(List.of(
                meta("name", "VARCHAR"), meta("amount", "INT")));
        bind(meta);
        when(formulaConfigService.resolve("cfg1")).thenReturn(runtime(
                List.of(new FormulaColumn("amount", "price*quantity", true)), List.of()));
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1);

        service.edit("cfg1", "1", map("name", "甲"));

        ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);
        verify(jdbcTemplate).update(sqlCaptor.capture(), any(Object[].class));
        assertFalse(sqlCaptor.getValue().contains("\"f_amount\""), "局部更新未携带公式列时不得碰物化值");
    }

    @Test
    void editCarryingFormulaPropRecalculatesMaterializedColumn() {
        AvueTableMetaService.TableMeta meta = metaWith(List.of(
                meta("name", "VARCHAR"), meta("price", "NUMERIC"), meta("quantity", "INT"), meta("amount", "INT")));
        bind(meta);
        when(formulaConfigService.resolve("cfg1")).thenReturn(runtime(
                List.of(new FormulaColumn("amount", "price*quantity", true)), List.of()));
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1);

        service.edit("cfg1", "1", map("price", 20, "quantity", 4, "amount", 888));

        ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Object[]> argCaptor = ArgumentCaptor.forClass(Object[].class);
        verify(jdbcTemplate).update(sqlCaptor.capture(), argCaptor.capture());
        assertTrue(sqlCaptor.getValue().contains("\"f_amount\""), "编辑携带公式列时应重算并写回物化列");
        boolean hasComputed = false;
        for (Object arg : argCaptor.getValue()) {
            if (arg instanceof BigDecimal bd && bd.compareTo(new BigDecimal("80")) == 0) {
                hasComputed = true;
            }
        }
        assertTrue(hasComputed, "编辑重算值应为 20*4=80，而不是提交的 888");
    }

    /**
     * P0-5：局部更新携带了公式列、但依赖列未带全 → 公式结果为空。
     * 该物化列必须从 UPDATE 中撤回（保库内原值），不得把空值写进去把金额清掉。
     */
    @Test
    void editFormulaResultEmptyRemovesColumnFromUpdate() {
        AvueTableMetaService.TableMeta meta = metaWith(List.of(
                meta("name", "VARCHAR"), meta("price", "NUMERIC"), meta("quantity", "INT"), meta("amount", "INT")));
        bind(meta);
        when(formulaConfigService.resolve("cfg1")).thenReturn(runtime(
                List.of(new FormulaColumn("amount", "price*quantity", true)), List.of()));
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1);

        // 只改 price，缺 quantity → 计算结果 null → 撤回物化列
        service.edit("cfg1", "1", map("price", 20, "amount", null));

        ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);
        verify(jdbcTemplate).update(sqlCaptor.capture(), any(Object[].class));
        assertFalse(sqlCaptor.getValue().contains("\"f_amount\""),
                "公式结果为空时不得把物化列写空，应撤回该列保住库内原值");
    }

    /**
     * P0-4：回显期公式表达式不可求值（如除零）→ 该行公式列置空 + WARN，
     * 拖动整个列表/详情接口不能因为一行脏数据而 500。
     */
    @Test
    @SuppressWarnings("unchecked")
    void pageFormulaEvaluationFailureDegradesToNull() {
        AvueTableMetaService.TableMeta meta = metaWith(List.of(
                meta("name", "VARCHAR"), meta("price", "NUMERIC"), meta("amount", "NUMERIC")));
        bind(meta);
        when(formulaConfigService.resolve("cfg1")).thenReturn(runtime(
                List.of(new FormulaColumn("amount", "price/0", false)), List.of()));
        // count
        when(jdbcTemplate.queryForObject(anyString(), eq(Long.class), any(Object[].class))).thenReturn(1L);
        // 数据页
        when(jdbcTemplate.queryForList(anyString(), any(Object[].class))).thenReturn(List.of(Map.of(
                "f_name", "甲", "f_price", 10)));

        Map<String, Object> result = service.page("cfg1", 1, 20, null, null, null);

        List<Map<String, Object>> records = (List<Map<String, Object>>) result.get("records");
        assertEquals(1, records.size());
        assertNull(records.get(0).get("amount"), "公式求值失败的列应降级为 null，而不是让接口抛异常");
    }

    // -------------------- 分页：物理列全量 SQL 汇总 + 公式列内存汇总 --------------------

    @Test
    @SuppressWarnings("unchecked")
    void pageReturnsPhysicalSqlSummaryAndFormulaMemorySummary() {
        AvueTableMetaService.TableMeta meta = metaWith(List.of(
                meta("name", "VARCHAR"),
                meta("price", "NUMERIC"),
                meta("quantity", "INT"),
                meta("age", "INT")));
        bind(meta);
        when(formulaConfigService.resolve("cfg1")).thenReturn(runtime(
                List.of(new FormulaColumn("amount", "price*quantity", false)),
                List.of(new SummaryColumn("age", "sum"), new SummaryColumn("amount", "sum"))));
        // count
        when(jdbcTemplate.queryForObject(anyString(), eq(Long.class), any(Object[].class))).thenReturn(1L);
        // 数据页
        when(jdbcTemplate.queryForList(anyString(), any(Object[].class))).thenReturn(List.of(Map.of(
                "f_name", "甲", "f_price", 10, "f_quantity", 3, "f_age", 30)));
        // 物理列聚合（age → s0 = 300）
        when(jdbcTemplate.queryForMap(anyString(), any(Object[].class))).thenReturn(Map.of("s0", 300L));

        Map<String, Object> result = service.page("cfg1", 1, 20, null, null, null);

        Map<String, Object> summary = (Map<String, Object>) result.get("summary");
        assertEquals(300L, summary.get("age"), "物理列汇总为全量 SQL 聚合");
        assertEquals(new BigDecimal("30"), summary.get("amount"), "公式列无物理列，汇总走当前页内存聚合 10*3");
        // 记录里公式列也应以计算值回显
        List<Map<String, Object>> records = (List<Map<String, Object>>) result.get("records");
        assertEquals(new BigDecimal("30"), records.get(0).get("amount"));
    }
}