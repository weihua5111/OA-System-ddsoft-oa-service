package org.flowengine.okr.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.okr.domain.entity.FeOkrChangeLog;
import org.flowengine.okr.domain.enums.ChangeActionEnum;
import org.flowengine.okr.domain.repository.FeOkrChangeLogRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 变更留痕应用服务测试。
 *
 * <p>20261010-chenweihua：留痕的价值全在「完整性」——漏记一条，
 * 复盘时那段历史就断档。因此测试重点是「哪些操作必须留痕」以及「原因必填」。
 */
@Tag("dev")
@DisplayName("变更留痕应用服务")
class ChangeLogApplicationServiceTest {

    private StubChangeLogRepository repo;
    private ChangeLogApplicationService service;

    @BeforeEach
    void setUp() {
        repo = new StubChangeLogRepository();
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
            assertEquals(1, repo.rows.size());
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

    // ---------- 内存桩 ----------

    private static class StubChangeLogRepository implements FeOkrChangeLogRepository {
        final List<FeOkrChangeLog> rows = new ArrayList<>();

        void store(FeOkrChangeLog l) {
            rows.add(l);
        }

        @Override
        public List<FeOkrChangeLog> selectByTarget(String targetType, Long targetId) {
            return rows.stream()
                    .filter(r -> targetType.equals(r.getTargetType()) && targetId.equals(r.getTargetId()))
                    .toList();
        }

        @Override
        public List<FeOkrChangeLog> selectByCycleId(Long cycleId) {
            return rows.stream().filter(r -> cycleId.equals(r.getCycleId())).toList();
        }

        @Override
        public org.flowengine.okr.domain.common.PageResult<FeOkrChangeLog> selectPage(
                int pageNum, int pageSize, Long cycleId, String targetType, Long targetId, String action) {
            return org.flowengine.okr.domain.common.PageResult.of(rows, rows.size(), pageNum, pageSize);
        }

        @Override
        public Long insert(FeOkrChangeLog changeLog) {
            changeLog.setId((long) (rows.size() + 1000));
            rows.add(changeLog);
            return changeLog.getId();
        }
    }
}
