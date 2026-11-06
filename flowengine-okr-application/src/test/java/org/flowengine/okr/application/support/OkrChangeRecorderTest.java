package org.flowengine.okr.application.support;

import org.flowengine.okr.application.service.ChangeLogApplicationService;
import org.flowengine.okr.domain.entity.FeOkrChangeLog;
import org.flowengine.okr.domain.entity.FeOkrCycle;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;
import org.flowengine.okr.domain.enums.ChangeActionEnum;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 自动留痕器测试。
 *
 * <p>20261106-chenweihua：留痕器是六个应用服务共用的唯一实现点，它的一条口径错误会同时
 * 错在六个地方，所以这里逐条钉住它的判据：什么算「改了」、什么必须<b>不</b>算、
 * 以及缺快照时为什么不许静默跳过。
 */
@Tag("dev")
@DisplayName("OKR 自动留痕器")
class OkrChangeRecorderTest {

    private OkrTestChangeRecorder fixture;
    private OkrChangeRecorder recorder;

    @BeforeEach
    void setUp() {
        fixture = new OkrTestChangeRecorder();
        recorder = fixture.recorder();
    }

    private FeOkrKeyResult kr(String title, String target) {
        FeOkrKeyResult k = new FeOkrKeyResult();
        k.setId(200L);
        k.setCycleId(100L);
        k.setObjectiveId(300L);
        k.setTitle(title);
        k.setMetricType("numeric");
        k.setDirection("increase");
        k.setStartValue(BigDecimal.ZERO);
        k.setTargetValue(new BigDecimal(target));
        k.setCurrentValue(new BigDecimal("50"));
        k.setProgress(50);
        k.setOwnerId(100L);
        k.setDelFlag("0");
        return k;
    }

    @Nested
    @Tag("dev")
    @DisplayName("快照范围")
    class SnapshotScope {

        @Test
        @Tag("dev")
        @DisplayName("审计列不进快照：每次写库它们都变，进了就是把一条真改动埋进四条噪音")
        void excludesAuditColumns() {
            FeOkrKeyResult k = kr("KR1", "100");
            k.setCreateBy(1L);
            k.setCreateTime(java.time.LocalDateTime.now());
            k.setVersion(3);
            k.setTenantId("000000");

            Map<String, Object> snapshot = recorder.trace(k);

            assertFalse(snapshot.containsKey("createBy"));
            assertFalse(snapshot.containsKey("createTime"));
            assertFalse(snapshot.containsKey("version"));
            assertFalse(snapshot.containsKey("tenantId"));
            assertFalse(snapshot.containsKey("delFlag"));
            assertFalse(snapshot.containsKey("id"));
            assertTrue(snapshot.containsKey("title"));
        }

        @Test
        @Tag("dev")
        @DisplayName("派生三值不进快照：progress 出现在编辑留痕里，红线就成了「看起来能被手改」")
        void excludesDerivedValues() {
            Map<String, Object> snapshot = recorder.trace(kr("KR1", "100"));

            assertFalse(snapshot.containsKey("progress"));
            assertFalse(snapshot.containsKey("currentValue"));
            assertFalse(snapshot.containsKey("ownerName"), "ownerName 是无表列的展示字段，记它等于把一次改动记两遍");
        }

        @Test
        @Tag("dev")
        @DisplayName("日期按 ISO 编码：默认的 [2026,1,1] 数组在变更页无法展示")
        void encodesDatesAsIso() {
            FeOkrCycle cycle = new FeOkrCycle();
            cycle.setId(1L);
            cycle.setCycleName("2026Q1");
            cycle.setStartDate(LocalDate.of(2026, 1, 1));

            String json = recorder.snapshotJson(cycle);

            assertTrue(json.contains("\"2026-01-01\""), "实际快照：" + json);
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("逐字段比对")
    class FieldDiff {

        @Test
        @Tag("dev")
        @DisplayName("改了几个字段就写几条，未变的字段一条都不写")
        void writesOneRowPerChangedField() {
            FeOkrKeyResult before = kr("KR1", "100");
            Map<String, Object> snapshot = recorder.trace(before);

            FeOkrKeyResult after = kr("KR2", "100");
            after.setWeight(new BigDecimal("30"));
            recorder.recordFieldChanges("key_result", 200L, 100L, snapshot, after, null);

            List<String> fields = fixture.fields("key_result", 200L);
            assertEquals(List.of("title", "weight"), fields);
        }

        @Test
        @Tag("dev")
        @DisplayName("8500.0000 改成 8500 不算变更：按 equals 判会留一堆假改动")
        void treatsEqualNumbersAsUnchanged() {
            FeOkrKeyResult before = kr("KR1", "8500.0000");
            Map<String, Object> snapshot = recorder.trace(before);

            recorder.recordFieldChanges("key_result", 200L, 100L, snapshot, kr("KR1", "8500"), null);

            assertEquals(0, fixture.rows().size());
        }

        @Test
        @Tag("dev")
        @DisplayName("首尾空白的差异不算变更：粘贴进来的标题常带一个空格")
        void ignoresSurroundingWhitespace() {
            FeOkrKeyResult before = kr("KR1", "100");
            Map<String, Object> snapshot = recorder.trace(before);

            recorder.recordFieldChanges("key_result", 200L, 100L, snapshot, kr("  KR1  ", "100"), null);

            assertEquals(0, fixture.rows().size());
        }

        @Test
        @Tag("dev")
        @DisplayName("缺改动前快照必须报错：留痕一旦可以悄悄不发生，它就不再是留痕")
        void rejectsMissingSnapshot() {
            assertThrows(IllegalArgumentException.class, () ->
                    recorder.recordFieldChanges("key_result", 200L, 100L, null, kr("KR1", "100"), null));
            assertThrows(IllegalArgumentException.class, () ->
                    recorder.recordFieldChanges("key_result", 200L, 100L, Map.of(), null, null));
        }

        @Test
        @Tag("dev")
        @DisplayName("没有业务原因时退化成字段级描述，原因列绝不留空")
        void fallsBackToFieldDescription() {
            FeOkrKeyResult before = kr("KR1", "100");
            Map<String, Object> snapshot = recorder.trace(before);

            recorder.recordFieldChanges("key_result", 200L, 100L, snapshot, kr("KR1 提升营收", "100"), "  ");

            FeOkrChangeLog row = fixture.rows().getFirst();
            assertEquals("title：KR1 → KR1 提升营收", row.getChangeReason());
        }

        @Test
        @Tag("dev")
        @DisplayName("业务原因优先于字段描述：复盘读的是当时那句解释")
        void businessReasonWins() {
            FeOkrKeyResult before = kr("KR1", "100");
            Map<String, Object> snapshot = recorder.trace(before);

            recorder.recordFieldChanges("key_result", 200L, 100L, snapshot, kr("KR2", "100"), "客户口径变更");

            fixture.rowsFor("key_result", 200L)
                    .forEach(row -> assertEquals("客户口径变更", row.getChangeReason()));
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("前后值编码")
    class ValueEncoding {

        @Test
        @Tag("dev")
        @DisplayName("标量按 JSON 编码：裸串落 jsonb 列会被 PostgreSQL 判非法")
        void encodesScalarsAsJson() {
            assertEquals("\"KR1\"", recorder.json("KR1"));
            assertEquals("8500", recorder.json(new BigDecimal("8500")));
            assertEquals("true", recorder.json(Boolean.TRUE));
            assertNull(recorder.json(null), "null 表示「该侧无值」，不能编码成字符串 null");
        }

        @Test
        @Tag("dev")
        @DisplayName("新建只填后值、删除只填前值")
        void createAndDeleteFillOneSideOnly() {
            recorder.recordCreate("key_result", 200L, 100L, kr("KR1", "100"), null);
            recorder.recordDelete("key_result", 200L, 100L, kr("KR1", "100"), null);

            List<FeOkrChangeLog> rows = fixture.rowsFor("key_result", 200L);
            assertEquals(2, rows.size());
            assertNull(rows.get(0).getBeforeValue());
            assertNotNullValue(rows.get(0).getAfterValue());
            assertNotNullValue(rows.get(1).getBeforeValue());
            assertNull(rows.get(1).getAfterValue());
            assertEquals("新建", rows.get(0).getChangeReason());
            assertEquals("删除", rows.get(1).getChangeReason());
        }

        private void assertNotNullValue(String json) {
            assertTrue(json != null && !json.isBlank(), "快照侧不应为空");
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("操作人口径")
    class Operator {

        /**
         * 20261106-chenweihua：单测环境没有登录态，走的就是「取不到真人」这条分支。
         * 断言它不抛异常、且姓名落成「系统」——伪造一个 user_id 会把责任安到某个真人头上，
         * 而留空姓名会让人以为这条记录坏了。
         */
        @Test
        @Tag("dev")
        @DisplayName("无登录态：id 留空、姓名记「系统」，且不影响留痕写入")
        void fallsBackToSystemOperator() {
            recorder.record("objective", 300L, 100L, ChangeActionEnum.UPDATE, "title",
                    "\"旧\"", "\"新\"", "口径调整");

            FeOkrChangeLog row = fixture.rows().getFirst();
            assertNull(row.getOperatorId());
            assertEquals("系统", row.getOperatorName());
        }
    }
}
