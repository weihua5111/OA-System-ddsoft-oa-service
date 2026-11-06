package org.flowengine.okr.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.okr.application.support.OkrTestChangeRecorder;
import org.flowengine.okr.domain.entity.FeOkrChangeLog;
import org.flowengine.okr.domain.enums.ChangeActionEnum;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 变更留痕应用服务测试。
 *
 * <p>20261010-chenweihua：留痕的价值全在「完整性」——漏记一条，
 * 复盘时那段历史就断档。因此测试重点是「哪些操作必须留痕」以及「原因必填」。
 *
 * <p>20261106-chenweihua：内存桩换用 {@link OkrTestChangeRecorder.InMemoryChangeLogRepository}
 * ——自动留痕接线后各服务测试都需要同一份桩，两处各写一遍必然出现行为不一致。
 */
@Tag("dev")
@DisplayName("变更留痕应用服务")
class ChangeLogApplicationServiceTest {

    private OkrTestChangeRecorder.InMemoryChangeLogRepository repo;
    private ChangeLogApplicationService service;

    @BeforeEach
    void setUp() {
        repo = new OkrTestChangeRecorder().repository();
        service = new ChangeLogApplicationService(repo);
    }

    @Nested
    @Tag("dev")
    @DisplayName("记录变更")
    class Record {

        @Test
        @Tag("dev")
        @DisplayName("记录变更：写入目标、动作、快照与操作人")
        void shouldRecordFullEntry() {
            FeOkrChangeLog log = service.record("objective", 300L, 100L,
                    ChangeActionEnum.UPDATE, "targetValue",
                    "{\"targetValue\":100}", "{\"targetValue\":120}",
                    "业务增长超预期，上调目标", 1L, "张三");

            assertEquals("objective", log.getTargetType());
            assertEquals("update", log.getAction());
            assertEquals("业务增长超预期，上调目标", log.getChangeReason());
            assertEquals(1, repo.saved().size());
        }

        @Test
        @Tag("dev")
        @DisplayName("变更原因必填：空白原因必须拒绝")
        void shouldRequireReason() {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.record("objective", 300L, 100L, ChangeActionEnum.UPDATE,
                            "targetValue", null, null, "   ", 1L, "张三"));
            assertTrue(ex.getMessage().contains("原因"), "实际消息：" + ex.getMessage());
        }

        @Test
        @Tag("dev")
        @DisplayName("目标类型非法必须拒绝")
        void shouldRejectInvalidTargetType() {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.record("unknown_type", 300L, 100L, ChangeActionEnum.UPDATE,
                            "targetValue", null, null, "原因", 1L, "张三"));
            assertTrue(ex.getMessage().contains("目标类型"), "实际消息：" + ex.getMessage());
        }

        @Test
        @Tag("dev")
        @DisplayName("目标 id 为空必须拒绝")
        void shouldRejectMissingTargetId() {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.record("objective", null, 100L, ChangeActionEnum.UPDATE,
                            "targetValue", null, null, "原因", 1L, "张三"));
            assertTrue(ex.getMessage().contains("目标"), "实际消息：" + ex.getMessage());
        }

        @Test
        @Tag("dev")
        @DisplayName("放弃类动作允许跳过原因？——不允许，放弃是最需要解释的动作")
        void shouldRequireReasonForAbandon() {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.record("objective", 300L, 100L, ChangeActionEnum.ABANDON,
                            null, null, null, "", 1L, "张三"));
            assertTrue(ex.getMessage().contains("原因"), "实际消息：" + ex.getMessage());
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("查询")
    class Query {

        @Test
        @Tag("dev")
        @DisplayName("按目标查历史")
        void shouldListByTarget() {
            repo.store(new FeOkrChangeLog().setId(1L).setTargetType("objective")
                    .setTargetId(300L).setAction("update").setChangeReason("r").setDelFlag("0"));
            repo.store(new FeOkrChangeLog().setId(2L).setTargetType("key_result")
                    .setTargetId(200L).setAction("create").setChangeReason("r").setDelFlag("0"));

            List<FeOkrChangeLog> rows = service.history("objective", 300L);

            assertEquals(1, rows.size());
            assertEquals(300L, rows.getFirst().getTargetId());
        }

        @Test
        @Tag("dev")
        @DisplayName("目标类型非法必须拒绝查询")
        void shouldRejectInvalidTypeOnQuery() {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.history("bogus", 300L));
            assertTrue(ex.getMessage().contains("目标类型"), "实际消息：" + ex.getMessage());
        }
    }

    // ---------- 20261106 新增：jsonb 边界与列宽 ----------

    @Nested
    @Tag("dev")
    @DisplayName("快照与原因的入库边界")
    class ColumnBoundaries {

        @Test
        @Tag("dev")
        @DisplayName("非 JSON 文本必须挡在入库前：裸串落 jsonb 列只会在写库那一刻报语法错")
        void shouldRejectNonJsonSnapshot() {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.record("objective", 300L, 100L, ChangeActionEnum.UPDATE,
                            "targetValue", "从100改到120", "120", "口径调整", 1L, "张三"));
            assertTrue(ex.getMessage().contains("合法 JSON"), "实际消息：" + ex.getMessage());
            assertEquals(0, repo.saved().size(), "非法入参不允许留下半条记录");
        }

        @Test
        @Tag("dev")
        @DisplayName("标量快照放行：字段级留痕两侧大多就是数字与带引号的字符串")
        void shouldAcceptScalarJson() {
            service.record("key_result", 200L, 100L, ChangeActionEnum.UPDATE,
                    "targetValue", "100", "120", "口径调整", 1L, "张三");
            service.record("objective", 300L, 100L, ChangeActionEnum.UPDATE,
                    "title", "\"旧标题\"", "\"新标题\"", "改名", 1L, "张三");

            assertEquals(2, repo.saved().size());
            assertEquals("120", repo.saved().get(0).getAfterValue());
        }

        @Test
        @Tag("dev")
        @DisplayName("原因超列宽截断而不是报错：一个审计字段不该有威力回滚用户的保存")
        void shouldClampOverlongReason() {
            String longReason = "长".repeat(600);

            service.record("blocker", 500L, 100L, ChangeActionEnum.STATUS_CHANGE,
                    "status", null, "\"resolved\"", longReason, 1L, "张三");

            FeOkrChangeLog saved = repo.saved().getFirst();
            assertEquals(512, saved.getChangeReason().length());
            assertTrue(saved.getChangeReason().endsWith("…"), "截断必须留痕于数据本身");
        }

        @Test
        @Tag("dev")
        @DisplayName("操作人姓名按列宽截断：昵称来自外部用户表，长度不受本模块控制")
        void shouldClampOverlongOperatorName() {
            service.record("objective", 300L, 100L, ChangeActionEnum.UPDATE,
                    "title", null, "\"x\"", "改名", 1L, "名".repeat(200));

            assertEquals(128, repo.saved().getFirst().getOperatorName().length());
        }
    }
}
