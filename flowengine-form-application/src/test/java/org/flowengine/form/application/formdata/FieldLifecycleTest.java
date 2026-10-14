package org.flowengine.form.application.formdata;

import org.flowengine.form.domain.model.formdata.FieldLifecycle;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 20261013-chenweihua: 字段生命周期枚举测试（清单 B1 / F1.3 + F1.6）
 *
 * <p>开发时间：2026-10-13，作者：chenweihua</p>
 *
 * <p><b>类名与包名的特别说明</b>：测试类放在 application 层包下（而非 domain 层），
 * 因为它不只测枚举的 fromCode，还测 application 层的退役识别逻辑
 * （markRetiredFields）。测试的物理位置应与被测行为的主要发生层一致。</p>
 *
 * <p><b>为什么 fromCode 必须对未知值降级而不是抛异常</b>：
 * lifecycle 是「观测设施」，它坏了不该让建表流程失败。
 * 若这里抛 IllegalArgumentException，异步建表线程会被打断，
 * 用户看到的是「保存失败」而实际表单已保存成功 —— 比不给状态更糟。</p>
 */
@Tag("dev")
class FieldLifecycleTest {

    // ========== 用例 1-4：fromCode 反解 ==========

    @ParameterizedTest(name = "fromCode(\"{0}\") => {1}")
    @CsvSource({
            "ACTIVE,      ACTIVE",
            "RETIRED,     RETIRED",
            "DISABLED,    DISABLED",
            "retired,     RETIRED",        // 大小写不敏感
            "Disabled,    DISABLED",
            "'  RETIRED  ', RETIRED"       // 前后空格（DB varchar 常带空格）
    })
    @DisplayName("正常值与容错值应正确反解")
    void fromCode_normalAndTolerant(String code, FieldLifecycle expected) {
        assertEquals(expected, FieldLifecycle.fromCode(code));
    }

    @ParameterizedTest(name = "fromCode({0}) => ACTIVE（空值降级）")
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t", "\n"})
    @DisplayName("null / 空串 / 纯空白一律降级为 ACTIVE")
    void fromCode_nullOrBlank_returnsActive(String code) {
        assertEquals(FieldLifecycle.ACTIVE, FieldLifecycle.fromCode(code));
    }

    @ParameterizedTest(name = "fromCode(\"{0}\") => ACTIVE（非法值降级，不抛异常）")
    @ValueSource(strings = {"GARBAGE", "ACTIVE_", "retiredd", "0", "1", "已删除", "%%%"})
    @DisplayName("非法值必须降级为 ACTIVE 而不是抛异常 —— 观测设施坏了不该让建表失败")
    void fromCode_garbage_returnsActiveWithoutThrowing(String code) {
        FieldLifecycle actual = assertDoesNotThrow(() -> FieldLifecycle.fromCode(code),
            "fromCode 遇到非法值抛异常会把「一条观测字段坏了」升级成「整个建表失败」");
        assertEquals(FieldLifecycle.ACTIVE, actual);
    }

    // ========== 用例 5：退役 → 重新拖入同名 → 复活 ==========

    @Test
    @DisplayName("用例5：退役→重新拖入同名→复活，字段名差集驱动 lifecycle 流转")
    void retiredThenReAdded_revives() {
        // 旧 schema：三个字段
        FormSchema oldSchema = new FormSchema();
        oldSchema.setFields(Arrays.asList(
            field("remark", "备注"), field("amount", "金额"), field("oldField", "老字段")));

        // 用户删掉了 oldField
        FormSchema afterDelete = new FormSchema();
        afterDelete.setFields(Arrays.asList(field("remark", "备注"), field("amount", "金额")));

        List<String> retired = FormTableManagerService.markRetiredFields(oldSchema, afterDelete);
        assertEquals(List.of("oldField"), retired, "只有 oldField 应被识别为退役");

        // 用户又把同名字段 oldField 拖回来了（此时它已不在退役集合里）
        FormSchema afterReAdd = new FormSchema();
        afterReAdd.setFields(Arrays.asList(
            field("remark", "备注"), field("amount", "金额"), field("oldField", "老字段")));

        List<String> stillRetired = FormTableManagerService.markRetiredFields(afterDelete, afterReAdd);
        assertTrue(stillRetired.isEmpty(),
            "重新拖入同名字段后不应再有退役字段，lifecycle 应从 RETIRED 回到 ACTIVE");
    }

    // ========== 用例 6：退役字段的物理列未被 DROP ==========

    @Test
    @DisplayName("用例6：退役识别只改元数据状态，生成的 DDL 中不含任何 DROP COLUMN")
    void retiredFields_neverProduceDropColumn() {
        FormSchema schema = new FormSchema();
        schema.setFormKey("fd_6");
        schema.setFormVersion(1);
        schema.setFields(Arrays.asList(field("remark", "备注"), field("amount", "金额")));

        // 建表 SQL 是本类唯一会生成 DDL 的地方：物理列「永不 DROP」的保证就在这里。
        // 断言全文无 DROP —— 比断言「某个列还在」更强：
        // 后者需要连库，前者能在单测里守住这条不可逆操作的底线。
        String createSql = FormTableManagerService.generateCreateTableSqlStatic("fe_frm_fd_6_v1", schema);
        String upper = createSql.toUpperCase();
        assertFalse(upper.contains("DROP"), "建表 SQL 绝不应包含 DROP：" + createSql);

        // 同时确认 ADD COLUMN 路径同样不含 DROP
        String addSql = FormTableManagerService.generateAddColumnSqlStatic("fe_frm_fd_6_v1", field("remark", "备注"));
        assertFalse(addSql.toUpperCase().contains("DROP"), "ADD COLUMN 绝不应包含 DROP：" + addSql);
    }

    @Test
    @DisplayName("退役字段的物理列仍在建表模板中（列保留，数据保留）")
    void retiredField_columnStillExists() {
        FormSchema schema = new FormSchema();
        schema.setFormKey("fd_6");
        schema.setFormVersion(1);
        schema.setFields(Arrays.asList(field("remark", "备注"), field("retiredOne", "退役字段")));

        String createSql = FormTableManagerService.generateCreateTableSqlStatic("fe_frm_fd_6_v1", schema);
        assertTrue(createSql.contains("\"f_retiredOne\""),
            "退役字段的物理列 f_retiredOne 必须仍然存在于建表 SQL 中（物理列永不 DROP）");
    }

    // ========== F9.1 索引收敛 ==========

    @Test
    @DisplayName("F9.1：索引收敛到 3 个（form_id+form_version、create_time 部分索引、biz_key 部分唯一索引）")
    void indexStrategy_convergedToThree() {
        List<String> sqls = FormTableManagerService.generateIndexSqlsStatic("fe_frm_fd_6_v1");
        assertEquals(3, sqls.size(), "索引应收敛到 3 个（加主键与 inst_step 约束共 5），实际：" + sqls);

        String all = String.join(";", sqls).toLowerCase();
        // 低基数单列索引必须消失
        for (String dropped : new String[]{"(del_flag)", "(tenant_id)", "(data_status)", "(step_key)", "(starter)"}) {
            assertFalse(all.contains(dropped), "低基数单列索引不应再创建：" + dropped);
        }
        // 保留的两个普通索引
        assertTrue(all.contains("form_id, form_version"), "应保留按表单版本聚合的索引");
        assertTrue(all.contains("create_time desc"), "应保留按时间倒序的索引");
        assertTrue(all.contains("where del_flag = 0"), "时间索引应为部分索引（WHERE del_flag=0）");
        // 20261014-chenweihua：新增的 biz_key 部分唯一索引 —— upsertByBizKey 的冲突目标靠它
        assertTrue(all.contains("unique index") && all.contains("(form_key, biz_key)"),
            "应建 (form_key, biz_key) 的 UNIQUE INDEX，否则 ON CONFLICT 推断不到索引，非流程写入必失败：" + all);
        assertEquals("uk_frm_biz_" + "fd_6_v1".replaceAll("[^a-z0-9_]", ""),
            FormTableManagerService.generateBizUniqueIndexName("fe_frm_fd_6_v1"),
            "索引名须与存量表上已有的一致，否则存量表会多出一个等价冗余索引");
    }

    // ========== F4.2 建表模板 ==========

    @Test
    @DisplayName("F4.2：建表模板含 biz_key(VARCHAR(128)) 与 f_ext(JSONB)")
    void createTable_containsBizKeyAndFExt() {
        FormSchema schema = new FormSchema();
        schema.setFormKey("fd_6");
        schema.setFormVersion(1);
        schema.setFields(List.of(field("remark", "备注")));

        String sql = FormTableManagerService.generateCreateTableSqlStatic("fe_frm_fd_6_v1", schema);
        assertTrue(sql.contains("biz_key         VARCHAR(128)"), "建表模板必须含 biz_key VARCHAR(128)");
        assertTrue(sql.contains("f_ext           JSONB"), "建表模板必须含 f_ext JSONB");
    }

    // ========== F9.2 主键不用序列 ==========

    @Test
    @DisplayName("F9.2：id 为 BIGINT 且无序列默认值，主键以表级约束声明")
    void idIsBigintWithoutSequence() {
        FormSchema schema = new FormSchema();
        schema.setFormKey("fd_6");
        schema.setFormVersion(1);
        schema.setFields(List.of(field("remark", "备注")));

        String sql = FormTableManagerService.generateCreateTableSqlStatic("fe_frm_fd_6_v1", schema);
        String upper = sql.toUpperCase();
        assertTrue(upper.contains("ID              BIGINT"), "id 应为 BIGINT");
        assertFalse(upper.contains("BIGSERIAL"), "不应再有 BIGSERIAL（序列争用）");
        assertFalse(upper.contains("NEXTVAL"), "id 列不应带序列默认值");
        assertTrue(upper.contains("PRIMARY KEY (ID)"), "主键应以表级约束声明");
    }

    // ========== F6.1 advisory lock 键 ==========

    @Test
    @DisplayName("F6.1：同一 formKey 锁键稳定、不同 formKey 锁键不同、且恒为正数")
    void advisoryLockKey_isStableDistinctAndPositive() {
        long k1 = FormTableManagerService.advisoryLockKey("fd_6");
        long k2 = FormTableManagerService.advisoryLockKey("fd_6");
        long k3 = FormTableManagerService.advisoryLockKey("fd_1");

        assertEquals(k1, k2, "同一 formKey 必须得到同一把锁，否则并发控制形同虚设");
        assertTrue(k1 != k3, "不同 formKey 必须得到不同的锁");
        assertTrue(k1 > 0, "锁键必须恒为正数（PG bigint 有符号，清掉最高位避免溢出成负数区间）");
        assertTrue(k3 > 0, "锁键必须恒为正数");
    }

    // ========== helpers ==========

    private static FormSchema.FieldSchema field(String fieldName, String title) {
        FormSchema.FieldSchema f = new FormSchema.FieldSchema();
        f.setFieldName(fieldName);
        f.setTitle(title);
        f.setWidgetType("input");
        f.setDbType("VARCHAR");
        f.setDbLength(255);
        f.setNullable(1);
        return f;
    }
}
