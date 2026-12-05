package org.flowengine.form.application.formdata;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.flowengine.form.infrastructure.mapper.FrmPhysicalTableMapper;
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
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A14 —— 并发保存只建一张表（F6.1 会话级 advisory lock 的真实库验证）
 *
 * <p>开发时间：2026-10-14，作者：chenweihua</p>
 *
 * <p><b>为什么必须连真实 DataSource</b>：F6.1 的核心是「会话级 pg_advisory_lock + 独占连接」。
 * 锁的行为完全由 PostgreSQL 会话决定 —— 用 mock 出来的 DataSource 测，等于把要验证的东西
 * 自己伪造一遍：mock 天然串行、天然不冲突，一定通过，却什么也没证明。只有真库上多个线程
 * 各自持有独立连接同时抢锁，「是不是真的串行化了 DDL」才有意义。</p>
 *
 * <p><b>为什么用一次性 formKey 而不是改 fd_6</b>：本用例会真实建表。若指向 fd_6，
 * 一旦断言失败就可能在业务表上留下脏数据或副产物，且与其他测试互相干扰。
 * 用一个带时间戳的一次性 formKey，既隔离又可在 @AfterEach 里干净回收。</p>
 *
 * <p><b>断言为何以「数据库事实」为准而不是「调用返回」</b>：并发缺陷的典型表现是
 * 各线程都返回成功（都拿到表名），但库里实际建了两张表 / 插了两行元数据。
 * 因此最终判据落到 information_schema.tables 与 fe_frm_physical_table 的实际行数上。</p>
 *
 * @see FormTableManagerService#ensurePhysicalTable(FormSchema, String)
 */
@SpringBootTest(
        classes = PhysicalTableTestApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {
                // MybatisPlusConfig 与 Spring 事务自动配置都要注册 transactionInterceptor，
                // 打开覆盖允许前者胜出（与生产一致：生产靠排除 MybatisPlusAutoConfiguration 达到同样效果）。
                "spring.main.allow-bean-definition-overriding=true",
                // 连本机真实 PostgreSQL（与 dev 同库）：advisory lock 是会话级的，
                // 只有真库才会有真正的并发争用；H2 的内存态锁语义不同，不能替代。
                "spring.datasource.url=jdbc:postgresql://localhost:5432/postgres?useUnicode=true&characterEncoding=utf8&useSSL=false",
                "spring.datasource.username=postgres",
                "spring.datasource.password=1258zaq",
                "spring.datasource.driver-class-name=org.postgresql.Driver",
                // Hikari 连接池要能同时供 8 个并发线程各拿一条独占连接（F6.1 的锁前提），
                // 池子小于并发数会让线程在「等连接」而非「等锁」上阻塞，测不到目标行为。
                "spring.datasource.hikari.maximum-pool-size=16",
                "spring.datasource.hikari.minimum-idle=4"
        })
@Tag("dev")
@Tag("local")
class PhysicalTableConcurrencyTest {

    /** 测试上下文需 JWT 签名密钥（fail-fast 守门拒绝空密钥）；用运行时随机值，不把任何密钥落进源码 */
    @org.springframework.test.context.DynamicPropertySource
    static void jwtSecretKey(org.springframework.test.context.DynamicPropertyRegistry registry) {
        registry.add("sa-token.jwt-secret-key",
                () -> java.util.UUID.randomUUID().toString().replace("-", "")
                        + java.util.UUID.randomUUID().toString().replace("-", ""));
    }

    /** 并发线程数：够触发争用，又不至于把连接池打满 */
    private static final int CONCURRENCY = 8;

    @Autowired
    private FormTableManagerService tableManagerService;

    @Autowired
    private FrmPhysicalTableMapper physicalTableMapper;

    @Autowired
    private DataSource dataSource;

    /** 一次性 formKey：时间戳后缀保证与业务表、其他测试完全隔离 */
    private String formKey;
    private int formVersion;
    private String expectedTableName;

    @BeforeEach
    void setUp() {
        formKey = "a14conc" + System.currentTimeMillis() % 100000000L;
        formVersion = 1;
        expectedTableName = FormTableManagerService.generateTableName(formKey, formVersion);
        cleanup(); // 保险：同名残留先清掉，避免上一次异常中断留下的表影响本次断言
    }

    @AfterEach
    void tearDown() {
        cleanup();
    }

    @Test
    @DisplayName("A14：8 线程同时 ensurePhysicalTable —— 只建一张表、一行元数据、无异常")
    void concurrentEnsurePhysicalTable_createsExactlyOneTable() throws Exception {
        FormSchema schema = buildSchema();

        // 用栅栏把 8 个线程卡在同一起跑线：确保是「同时」抢锁，而不是排队依次执行。
        // 没有这个栅栏，第一个线程可能已经建完表、后 7 个才启动，测不出并发。
        CountDownLatch startGate = new CountDownLatch(1);
        CountDownLatch allDone = new CountDownLatch(CONCURRENCY);

        List<String> returnedTableNames = new CopyOnWriteArrayList<>();
        List<Throwable> errors = new CopyOnWriteArrayList<>();

        ExecutorService pool = Executors.newFixedThreadPool(CONCURRENCY);
        try {
            for (int i = 0; i < CONCURRENCY; i++) {
                pool.submit(() -> {
                    try {
                        startGate.await();
                        returnedTableNames.add(
                            tableManagerService.ensurePhysicalTable(schema, "A14_CONCURRENCY_TEST"));
                    } catch (Throwable t) {
                        errors.add(t);
                    } finally {
                        allDone.countDown();
                    }
                });
            }
            startGate.countDown(); // 同时放行
            boolean finished = allDone.await(60, TimeUnit.SECONDS);
            assertTrue(finished, "并发建表在 60s 内未全部返回，疑似死锁（advisory lock 未释放）");
        } finally {
            pool.shutdownNow();
        }

        // 1) 不允许任何异常：尤其 DuplicateKeyException（重复插元数据）与
        //    "relation already exists"（并发 CREATE TABLE 撞车）
        if (!errors.isEmpty()) {
            StringBuilder sb = new StringBuilder("并发建表出现异常：\n");
            for (Throwable t : errors) {
                sb.append("  - ").append(t).append('\n');
            }
            throw new AssertionError(sb.toString());
        }

        // 2) 所有线程返回同一个表名（不能有的线程算出别的名字）
        assertEquals(CONCURRENCY, returnedTableNames.size(), "应每个线程各返回一次表名");
        assertTrue(returnedTableNames.stream().allMatch(expectedTableName::equals),
            "所有线程必须返回同一张表名，实际：" + returnedTableNames);

        // 3) 数据库事实：物理表恰好一张
        assertEquals(1, countPhysicalTableInDb(expectedTableName),
            "并发建表必须只产出一张物理表，实际存在 " + countPhysicalTableInDb(expectedTableName) + " 张");

        // 4) 数据库事实：元数据恰好一行
        Long metaRows = physicalTableMapper.selectCount(
            new LambdaQueryWrapper<FrmPhysicalTablePO>()
                .eq(FrmPhysicalTablePO::getFormKey, formKey)
                .eq(FrmPhysicalTablePO::getFormVersion, formVersion));
        assertEquals(1L, metaRows,
            "并发建表必须只落一行元数据（多行意味着有线程绕过了锁重复插入）");

        // 5) 表上的唯一索引确实存在（并发下 IF NOT EXISTS 幂等，不应报错也不应缺失）
        //    索引名必须走生产同一份命名函数，而不是测试里另拼一套：
        //    生产规则是「去掉 fe_frm_ 前缀」而非「去掉全部非字母数字」（两者对下划线处理不同），
        //    自己拼会让断言永远查不到索引，把「测试写错」伪装成「索引缺失」。
        assertEquals(1, countIndexInDb(expectedTableName,
                FormTableManagerService.generateBizUniqueIndexName(expectedTableName)),
            "biz_key 唯一索引必须在并发建表后恰好存在一个");
    }

    @Test
    @DisplayName("A14（对照）：串行调用两次 ensurePhysicalTable 幂等，不重复建表")
    void sequentialEnsurePhysicalTable_isIdempotent() {
        FormSchema schema = buildSchema();
        String first = tableManagerService.ensurePhysicalTable(schema, "A14_CONCURRENCY_TEST");
        String second = tableManagerService.ensurePhysicalTable(schema, "A14_CONCURRENCY_TEST");

        assertEquals(first, second, "两次调用应返回同一张表名");
        assertEquals(1, countPhysicalTableInDb(expectedTableName), "重复保存不应产生第二张表");
        Long metaRows = physicalTableMapper.selectCount(
            new LambdaQueryWrapper<FrmPhysicalTablePO>()
                .eq(FrmPhysicalTablePO::getFormKey, formKey)
                .eq(FrmPhysicalTablePO::getFormVersion, formVersion));
        assertEquals(1L, metaRows, "重复保存不应产生第二行元数据");
    }

    // ===================== helpers =====================

    private FormSchema buildSchema() {
        FormSchema schema = new FormSchema();
        schema.setFormKey(formKey);
        schema.setFormVersion(formVersion);
        schema.setFormName("A14 并发建表测试");
        // 两个字段足够触发加列路径；字段用 input/VARCHAR 走最简 DDL
        List<FormSchema.FieldSchema> fields = new ArrayList<>();
        fields.add(field("concA", "并发字段A"));
        fields.add(field("concB", "并发字段B"));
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

    /** 查 information_schema 中该表的实际数量（0 或 1；>1 不可能因为 PG 表名唯一，故用于断言「存在且唯一」） */
    private int countPhysicalTableInDb(String tableName) {
        return queryInt("SELECT count(*) FROM information_schema.tables WHERE table_name = '" + tableName + "'");
    }

    private int countIndexInDb(String tableName, String indexName) {
        return queryInt("SELECT count(*) FROM pg_indexes WHERE tablename = '" + tableName
            + "' AND indexname = '" + indexName + "'");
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

    /**
     * 回收测试产物：DROP 物理表 + 清元数据 + 清字段元数据。
     * 顺序必须是先表后元数据（表可能不存在，IF EXISTS 兜底）。
     */
    private void cleanup() {
        String tableName = FormTableManagerService.generateTableName(formKey, formVersion);
        try (Connection conn = dataSource.getConnection();
             Statement st = conn.createStatement()) {
            st.execute("DROP TABLE IF EXISTS \"" + tableName + "\" CASCADE");
        } catch (Exception ignored) {
            // 清理失败不阻断测试结束；下一次 setUp 会再试一次
        }
        try {
            // 物理表元数据行：先按 formKey 定位出 id，再删字段元数据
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
