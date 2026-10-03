package org.flowengine.avue.application.migration;

import org.flowengine.avue.application.migration.AvueFieldDiff.Change;
import org.flowengine.form.application.formdata.FormSchema;
import org.flowengine.form.infrastructure.persistence.po.FrmFieldMetaPO;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 20261003-chenweihua：G1 漂移检测规则测试。
 * <p>
 * 意图：物理表与设计态 schema 对不上时只有三种真相——改名、删除、改类型。
 * 检测错一步，迁移就把还在用的列归档掉，所以判定规则必须钉死：
 * ①改名只认"新字段缺失 + title 相同 + 类型签名相同"三条件同时成立；
 * ②凑不齐三条件的消失列一律按删除归档（数据可回滚），绝不猜成改名；
 * ③新增列不在这里出计划——发布链路的增量 ADD COLUMN 已经负责，重复出计划会双加列。
 */
@Tag("dev")
@Tag("local")
class AvueFieldDiffTest {

    /** 物理表已登记列 */
    private static FrmFieldMetaPO meta(String fieldName, String comment, String dbType, Integer len) {
        FrmFieldMetaPO m = new FrmFieldMetaPO();
        m.setTableId(2L);
        m.setFieldName(fieldName);
        m.setDbColumn("f_" + fieldName);
        m.setDbComment(comment);
        m.setDbType(dbType);
        m.setDbLength(len);
        m.setDbDecimal(0);
        m.setNullable((short) 1);
        m.setWidgetType("input");
        return m;
    }

    /** 设计态目标字段 */
    private static FormSchema.FieldSchema target(String field, String title, String dbType, Integer len) {
        FormSchema.FieldSchema f = new FormSchema.FieldSchema();
        f.setFieldName(field);
        f.setTitle(title);
        f.setWidgetType("input");
        f.setDbType(dbType);
        f.setDbLength(len);
        f.setDbDecimal(0);
        f.setNullable(1);
        return f;
    }

    @Test
    void renameNeedsTitleAndTypeMatch() {
        List<Change> changes = AvueFieldDiff.plan(
                List.of(meta("amount", "金额", "VARCHAR", 255)),
                List.of(target("total", "金额", "VARCHAR", 255)));

        assertEquals(1, changes.size());
        assertEquals(AvueFieldDiff.KIND_RENAME, changes.get(0).kind());
        assertEquals("amount", changes.get(0).oldMeta().getFieldName());
        assertEquals("total", changes.get(0).newField().getFieldName());
    }

    /** title 相同但类型也变了 → 只按删除处理：猜"改名+改类型"二合一会把两种风险绑在同一条路径上 */
    @Test
    void typeChangedAlongWithRenameFallsBackToDrop() {
        List<Change> changes = AvueFieldDiff.plan(
                List.of(meta("amount", "金额", "VARCHAR", 255)),
                List.of(target("total", "金额", "BIGINT", null)));

        assertEquals(1, changes.size());
        assertEquals(AvueFieldDiff.KIND_DROP, changes.get(0).kind());
    }

    /** 同名再改注释不算漂移：title 只用于改名判定，不参与同名匹配 */
    @Test
    void sameNameNoChange() {
        List<Change> changes = AvueFieldDiff.plan(
                List.of(meta("amount", "金额", "VARCHAR", 255)),
                List.of(target("amount", "金额（改）", "VARCHAR", 255)));

        assertTrue(changes.isEmpty());
    }

    @Test
    void sameNameDifferentTypeIsTypeChange() {
        List<Change> changes = AvueFieldDiff.plan(
                List.of(meta("age", "年龄", "VARCHAR", 255)),
                List.of(target("age", "年龄", "BIGINT", null)));

        assertEquals(1, changes.size());
        assertEquals(AvueFieldDiff.KIND_TYPE, changes.get(0).kind());
    }

    /** VARCHAR(255) 扩到 VARCHAR(500) 也是类型漂移，长度参与签名比较 */
    @Test
    void lengthChangeIsTypeChange() {
        List<Change> changes = AvueFieldDiff.plan(
                List.of(meta("name", "姓名", "VARCHAR", 255)),
                List.of(target("name", "姓名", "VARCHAR", 500)));

        assertEquals(1, changes.size());
        assertEquals(AvueFieldDiff.KIND_TYPE, changes.get(0).kind());
    }

    /** 消失且无匹配 → 删除归档；目标新增列不产出计划（发布链路已负责加列） */
    @Test
    void orphanColumnDropsAndNewFieldIsIgnored() {
        List<Change> changes = AvueFieldDiff.plan(
                List.of(meta("legacy", "旧字段", "VARCHAR", 255)),
                List.of(target("brand_new", "新字段", "VARCHAR", 255)));

        assertEquals(1, changes.size());
        assertEquals(AvueFieldDiff.KIND_DROP, changes.get(0).kind());
        assertEquals("legacy", changes.get(0).oldMeta().getFieldName());
    }

    /** 多条同时漂移：按登记顺序逐项判定，改名、删除、改类型互不干扰 */
    @Test
    void mixedDrift() {
        List<Change> changes = AvueFieldDiff.plan(
                List.of(meta("a", "甲", "VARCHAR", 255), meta("b", "乙", "VARCHAR", 255),
                        meta("c", "丙", "VARCHAR", 64)),
                List.of(target("x", "甲", "VARCHAR", 255), target("c", "丙", "BIGINT", null)));

        assertEquals(3, changes.size());
        assertEquals(AvueFieldDiff.KIND_RENAME, changes.get(0).kind());
        assertEquals(AvueFieldDiff.KIND_DROP, changes.get(1).kind());
        assertEquals(AvueFieldDiff.KIND_TYPE, changes.get(2).kind());
    }

    /** 空标题不参与改名匹配——form-create 的分组节点没 title，匹配上就会误归档 */
    @Test
    void blankTitleNeverMatchesRename() {
        List<Change> changes = AvueFieldDiff.plan(
                List.of(meta("a", "", "VARCHAR", 255)),
                List.of(target("b", "", "VARCHAR", 255)));

        assertEquals(1, changes.size());
        assertEquals(AvueFieldDiff.KIND_DROP, changes.get(0).kind());
    }
}
