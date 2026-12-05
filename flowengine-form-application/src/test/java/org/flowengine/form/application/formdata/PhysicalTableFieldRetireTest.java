package org.flowengine.form.application.formdata;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.flowengine.form.domain.model.formdata.FieldLifecycle;
import org.flowengine.form.infrastructure.mapper.FrmFieldMetaMapper;
import org.flowengine.form.infrastructure.mapper.FrmPhysicalTableMapper;
import org.flowengine.form.infrastructure.persistence.po.FrmFieldMetaPO;
import org.flowengine.form.infrastructure.persistence.po.FrmPhysicalTablePO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A8 —— 设计器删组件后「列不 DROP、lifecycle=RETIRED、历史值不丢」的真实库验证
 *
 * <p>开发时间：2026-10-14，作者：chenweihua</p>
 *
 * <p><b>为什么必须连真实库而不是继续用纯单测</b>：{@code FieldLifecycleTest} 已经覆盖了
 * {@code markRetiredFields} 的差集计算与「建表 SQL 不含 DROP」这两条<b>静态</b>性质。
 * 但 A8 要验的是一个<b>跨组件、跨存储</b>的端到端承诺：把新 schema 灌进增量同步路径后，
 * ① {@code fe_frm_field_meta.lifecycle} 真的被改成了 RETIRED（走 JdbcTemplate 直写，不是内存变量）；
 * ② 物理表里那一列<b>真的还在</b>（PG 目录表能查到）；
 * ③ 列里原有的<b>数据真的还在</b>。这三条都只有在真库上才有意义 —— 用 mock 的 DataSource
 * 等于把要验证的三件事各自伪造一遍，必然全绿却什么都没证明。</p>
 *
 * <p><b>为什么要造「历史值」再退役，而不是建完表直接退役</b>：退役的全部意义就是「保住老数据」。
 * 如果列里从来没有数据，「列还在」就是一句空话 —— 一个把列清空的实现也能通过。
 * 因此本用例先写入一行带值的记录，再触发退役，最后回读值与列结构。</p>
 *
 * <p><b>为什么用一次性 formKey 而不是改业务表 fd_6</b>：本用例会真实建表并向其写数据。
 * 指向 fd_6 一旦断言失败就会在业务表上留脏数据，且与其他测试互相干扰。
 * 带时间戳的一次性 formKey 既隔离，又能在 {@code @AfterEach} 里干净回收。</p>
 *
 * <p><b>判据为什么落在「数据库事实」而不是「调用返回」</b>：退役的典型故障是
 * 接口返回正常（没有异常、表名照旧），但元数据没改、或者列被顺手 DROP 掉。
 * 所以断言全部走 SQL 直查：information_schema.columns 看列在不在、
 * fe_frm_field_meta 看状态、物理表 SELECT 看值。</p>
 *
 * @see FormTableManagerService#syncFieldLifecycles(FrmPhysicalTablePO, FormSchema)
 * @see FormTableManagerService#markRetiredFields(FormSchema, FormSchema)
 */
@SpringBootTest(
        classes = PhysicalTableTestApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {
                // MybatisPlusConfig 与 Spring 事务自动配置都要注册 transactionInterceptor，
                // 打开覆盖允许前者胜出（与生产一致：生产靠排除 MybatisPlusAutoConfiguration 达到同样效果）。
                "spring.main.allow-bean-definition-overriding=true",
                // 连本机真实 PostgreSQL（与 dev 同库）：退役判定依赖 information_schema 的真实列清单，
                // 内存库的表结构语义与 PG 不同（尤其是「列是否真实存在」这一判据），不能替代。
                "spring.datasource.url=jdbc:postgresql://localhost:5432/postgres?useUnicode=true&characterEncoding=utf8&useSSL=false",
                "spring.datasource.username=postgres",
                "spring.datasource.password=1258zaq",
                "spring.datasource.driver-class-name=org.postgresql.Driver",
                "spring.datasource.hikari.maximum-pool-size=8",
                "spring.datasource.hikari.minimum-idle=2"
        })
@Tag("dev")
@Tag("local")
class PhysicalTableFieldRetireTest {

    /** 测试上下文需 JWT 签名密钥（fail-fast 守门拒绝空密钥）；用运行时随机值，不把任何密钥落进源码 */
    @org.springframework.test.context.DynamicPropertySource
    static void jwtSecretKey(org.springframework.test.context.DynamicPropertyRegistry registry) {
        registry.add("sa-token.jwt-secret-key",
                () -> java.util.UUID.randomUUID().toString().replace("-", "")
                        + java.util.UUID.randomUUID().toString().replace("-", ""));
    }

    @Autowired
    private FormTableManagerService tableManagerService;

    @Autowired
    private FrmPhysicalTableMapper physicalTableMapper;

    @Autowired
    private FrmFieldMetaMapper fieldMetaMapper;

    @Autowired
    private DataSource dataSource;

    /** 一次性 formKey：时间戳后缀保证与业务表、其他测试完全隔离 */
    private String formKey;
    private int formVersion;
    private String tableName;

    @BeforeEach
    void setUp() {
        formKey = "a8retire" + System.currentTimeMillis() % 100000000L;
        formVersion = 1;
        tableName = FormTableManagerService.generateTableName(formKey, formVersion);
        cleanup(); // 保险：同名残留先清掉，避免上一次异常中断留下的表影响本次断言
    }

    @AfterEach
    void tearDown() {
        cleanup();
    }

    @Test
    @DisplayName("A8：删组件后字段退役 —— 元数据 RETIRED、物理列仍在、历史值仍在")
    void retiredField_keepsColumnAndData_marksLifecycleRetired() throws Exception {
        // ---------- 阶段 1：两字段 schema 建表，写一行「历史值」 ----------
        FormSchema withBoth = buildSchema(List.of("retireKeep", "stillHere"));
        tableManagerService.ensurePhysicalTable(withBoth, "A8_RETIRE_TEST");

        assertEquals(1, countPhysicalTableInDb(tableName), "前置条件：物理表应已建好");
        // 写入历史值：退役的全部意义就是保住它。
        // 必须显式提供 id / inst_id：
        //    · id 是 BIGINT 无序列默认值（F9.2），由应用侧雪花算法生成 —— 省掉会撞 not-null；
        //    · inst_id 也是 NOT NULL，且表上有 UNIQUE(inst_id, step_id)（支持同一表单多步骤独立保存），
        //      所以每行必须给不同的 inst_id，否则第二行会撞唯一约束。
        //    这两条都不是建表缺陷，而是本测试补写行的最小必要列，与生产写入路径保持一致。
        executeUpdate("INSERT INTO \"" + tableName + "\""
            + " (id, inst_id, step_id, form_key, form_version, biz_key, del_flag,"
            + " \"f_retireKeep\", \"f_stillHere\")"
            + " VALUES (" + snowflakeId() + ", 'a8-inst-1', 'step_1', '" + formKey + "', " + formVersion
            + ", 'a8-biz-1', 0, 'KEEP_ME', 'STILL_ME')");
        assertEquals(1, queryInt("SELECT count(*) FROM \"" + tableName + "\" WHERE biz_key = 'a8-biz-1'"),
            "前置条件：历史值应已写入");

        // 前置条件：两个字段元数据都是 ACTIVE
        assertEquals(FieldLifecycle.ACTIVE.name(), lifecycleOf("retireKeep"), "前置条件：retireKeep 初始应为 ACTIVE");
        assertEquals(FieldLifecycle.ACTIVE.name(), lifecycleOf("stillHere"), "前置条件：stillHere 初始应为 ACTIVE");

        // ---------- 阶段 2：新 schema 删掉 retireKeep，触发增量同步 ----------
        FormSchema withOne = buildSchema(List.of("stillHere"));
        // 同一 formKey + 同一 version：走 doEnsurePhysicalTable 的「表与元数据都在」分支
        // ⇒ syncAddColumnsIfNeeded + syncFieldLifecycles，正是退役逻辑的入口
        String returned = tableManagerService.ensurePhysicalTable(withOne, "A8_RETIRE_TEST");
        assertEquals(tableName, returned, "增量同步应复用同一张表，不应重建");

        // ---------- 阶段 3：三条数据库事实断言 ----------

        // 3.1 元数据：被删字段必须置 RETIRED
        assertEquals(FieldLifecycle.RETIRED.name(), lifecycleOf("retireKeep"),
            "设计器删掉组件后 fe_frm_field_meta.lifecycle 必须变为 RETIRED");
        // 3.2 元数据：保留字段不受影响，仍是 ACTIVE（防止「一刀切全改」的实现蒙混过关）
        assertEquals(FieldLifecycle.ACTIVE.name(), lifecycleOf("stillHere"),
            "未删除的字段不应被误改生命周期");
        // 3.3 元数据：RETIRED 不等于删除，行本身必须还在
        assertEquals(1, countFieldMeta("retireKeep"),
            "退役字段的元数据行必须保留（退役 ≠ 删除）");

        // 3.4 物理列：必须仍在 PG 目录中（退役字段的列永不 DROP）
        assertTrue(columnExists(tableName, "f_retireKeep"),
            "退役字段的物理列 f_retireKeep 必须仍然存在 —— 一旦 DROP 就意味着历史数据永久丢失");

        // 3.5 历史值：必须原样可读
        assertEquals("KEEP_ME", queryString(
                "SELECT \"f_retireKeep\" FROM \"" + tableName + "\" WHERE biz_key = 'a8-biz-1'"),
            "退役字段列中的历史值必须完好无损");

        // 3.6 对照：保留字段的值也在（证明上面的断言不是「整表都读不到」的假阳性）
        assertEquals("STILL_ME", queryString(
                "SELECT \"f_stillHere\" FROM \"" + tableName + "\" WHERE biz_key = 'a8-biz-1'"),
            "保留字段的历史值同样应完好");
    }

    @Test
    @DisplayName("A8（复活）：删了又拖回同名组件 —— lifecycle 从 RETIRED 回到 ACTIVE，历史值立即可见")
    void reAddedField_revivesToActive_keepsOldValue() throws Exception {
        // 阶段 1：建表 + 写值
        tableManagerService.ensurePhysicalTable(buildSchema(List.of("reviveMe", "otherField")), "A8_RETIRE_TEST");
        executeUpdate("INSERT INTO \"" + tableName + "\""
            + " (id, inst_id, step_id, form_key, form_version, biz_key, del_flag,"
            + " \"f_reviveMe\", \"f_otherField\")"
            + " VALUES (" + snowflakeId() + ", 'a8-inst-2', 'step_1', '" + formKey + "', " + formVersion
            + ", 'a8-biz-2', 0, 'OLD_VALUE', 'X')");

        // 阶段 2：删掉 reviveMe → 退役
        tableManagerService.ensurePhysicalTable(buildSchema(List.of("otherField")), "A8_RETIRE_TEST");
        assertEquals(FieldLifecycle.RETIRED.name(), lifecycleOf("reviveMe"),
            "前置条件：删掉后应为 RETIRED");

        // 阶段 3：把同名组件拖回来 → 复活
        tableManagerService.ensurePhysicalTable(buildSchema(List.of("reviveMe", "otherField")), "A8_RETIRE_TEST");

        // 复活必须显式发生：否则用户看到「拖回来了但还是不能用」，且没有任何报错
        assertEquals(FieldLifecycle.ACTIVE.name(), lifecycleOf("reviveMe"),
            "重新拖入同名字段后 lifecycle 必须回到 ACTIVE");

        // 复活的价值在于「历史值立刻可见」—— 列和值都必须还在
        assertTrue(columnExists(tableName, "f_reviveMe"), "复活字段的物理列必须仍在");
        assertEquals("OLD_VALUE", queryString(
                "SELECT \"f_reviveMe\" FROM \"" + tableName + "\" WHERE biz_key = 'a8-biz-2'"),
            "复活后历史值必须立即可见（这正是「列永不 DROP」的收益）");
    }

    @Test
    @DisplayName("A8（边界）：人工 DISABLED 的字段不被自动同步改回 ACTIVE")
    void disabledField_isNotAutoRevived() throws Exception {
        // DISABLED 是人工状态（运维主动停用），自动同步只能处理 RETIRED ⇄ ACTIVE 这一条边。
        // 若这里被改回 ACTIVE，运维「停用某字段」的操作会被下一次保存悄悄撤销。
        tableManagerService.ensurePhysicalTable(buildSchema(List.of("manualOff", "normal")), "A8_RETIRE_TEST");

        executeUpdate("UPDATE fe_frm_field_meta SET lifecycle = 'DISABLED' WHERE table_id = "
            + currentTableId() + " AND field_name = 'manualOff'");
        assertEquals(FieldLifecycle.DISABLED.name(), lifecycleOf("manualOff"), "前置条件：应已置为 DISABLED");

        // schema 里仍然带着 manualOff（相当于正常保存一次）
        tableManagerService.ensurePhysicalTable(buildSchema(List.of("manualOff", "normal")), "A8_RETIRE_TEST");

        assertEquals(FieldLifecycle.DISABLED.name(), lifecycleOf("manualOff"),
            "人工 DISABLED 状态不应被自动同步覆盖成 ACTIVE");
    }

    // ===================== helpers =====================

    /**
     * 生成一个雪花 ID 用于手工 INSERT。
     * 用生产同一个生成器（{@code DefaultIdentifierGenerator}），而不是自己拼时间戳 ——
     * 物理表 id 的语义是「应用侧分配的雪花 ID」，测试自造一套编号只会离生产更远。
     */
    private static long snowflakeId() {
        return new com.baomidou.mybatisplus.core.incrementer.DefaultIdentifierGenerator()
                .nextId(new Object());
    }

    private FormSchema buildSchema(List<String> fieldNames) {
        FormSchema schema = new FormSchema();
        schema.setFormKey(formKey);
        schema.setFormVersion(formVersion);
        schema.setFormName("A8 字段退役测试");
        List<FormSchema.FieldSchema> fields = new ArrayList<>();
        for (String name : fieldNames) {
            fields.add(field(name, "字段" + name));
        }
        schema.setFields(fields);
        return schema;
    }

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

    /** 当前一次性 formKey 对应的物理表元数据行 id（用于直改字段元数据做前置构造） */
    private Long currentTableId() {
        FrmPhysicalTablePO po = physicalTableMapper.selectByFormKeyVersion(formKey, formVersion);
        assertNotNull(po, "前置条件：物理表元数据行应存在");
        return po.getId();
    }

    /**
     * 读某字段当前的 lifecycle。
     * 用 Mapper 查询而不是缓存 —— 退役是写库行为，必须看库里的真值。
     */
    private String lifecycleOf(String fieldName) {
        FrmFieldMetaPO meta = fieldMetaMapper.selectOne(
            new QueryWrapper<FrmFieldMetaPO>()
                .eq("table_id", currentTableId())
                .eq("field_name", fieldName));
        assertNotNull(meta, "字段元数据应存在：" + fieldName);
        return meta.getLifecycle();
    }

    private int countFieldMeta(String fieldName) {
        Long n = fieldMetaMapper.selectCount(new LambdaQueryWrapper<FrmFieldMetaPO>()
            .eq(FrmFieldMetaPO::getTableId, currentTableId())
            .eq(FrmFieldMetaPO::getFieldName, fieldName));
        return n == null ? 0 : n.intValue();
    }

    /** PG 目录表：某列是否真实存在（退役的核心承诺就是这一条） */
    private boolean columnExists(String tableName, String columnName) {
        return queryInt("SELECT count(*) FROM information_schema.columns"
            + " WHERE table_name = '" + tableName + "' AND column_name = '" + columnName + "'") > 0;
    }

    private int countPhysicalTableInDb(String tableName) {
        return queryInt("SELECT count(*) FROM information_schema.tables WHERE table_name = '" + tableName + "'");
    }

    private int queryInt(String sql) {
        try (Connection conn = dataSource.getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (Exception e) {
            throw new IllegalStateException("查询失败: " + sql, e);
        }
    }

    private String queryString(String sql) {
        try (Connection conn = dataSource.getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            return rs.next() ? rs.getString(1) : null;
        } catch (Exception e) {
            throw new IllegalStateException("查询失败: " + sql, e);
        }
    }

    private void executeUpdate(String sql) {
        try (Connection conn = dataSource.getConnection();
             Statement st = conn.createStatement()) {
            st.executeUpdate(sql);
        } catch (Exception e) {
            throw new IllegalStateException("执行失败: " + sql, e);
        }
    }

    /**
     * 回收测试产物：DROP 物理表 + 清字段元数据 + 清表元数据。
     * 顺序必须是先表后元数据（表可能不存在，IF EXISTS 兜底）。
     */
    private void cleanup() {
        String tn = FormTableManagerService.generateTableName(formKey, formVersion);
        try (Connection conn = dataSource.getConnection();
             Statement st = conn.createStatement()) {
            st.execute("DROP TABLE IF EXISTS \"" + tn + "\" CASCADE");
        } catch (Exception ignored) {
            // 清理失败不阻断测试结束；下一次 setUp 会再试一次
        }
        try {
            FrmPhysicalTablePO po = physicalTableMapper.selectByFormKeyVersion(formKey, formVersion);
            if (po != null) {
                try (Connection conn = dataSource.getConnection();
                     Statement st = conn.createStatement()) {
                    st.execute("DELETE FROM fe_frm_field_meta WHERE table_id = " + po.getId());
                }
                physicalTableMapper.deleteById(po.getId());
            }
        } catch (Exception ignored) {
            // 同上
        }
    }
}
