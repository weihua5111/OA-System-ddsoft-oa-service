package org.flowengine.okr.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.okr.application.support.OkrTestChangeRecorder;
import org.flowengine.okr.domain.entity.FeOkrChangeLog;
import org.flowengine.okr.domain.entity.FeOkrCycle;
import org.flowengine.okr.domain.enums.CycleStatusEnum;
import org.flowengine.okr.domain.repository.FeOkrCycleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 周期应用服务测试。
 * 20261010-chenweihua：用内存替身仓储（不连库），只验服务层的业务规则。
 * 重点覆盖四个容易写错、且出错后后果严重的规则：
 * ① 周次推算的边界（跨年、单日周期、非整数周）；
 * ② 当前周期全局唯一（设 A 为当前必须自动把 B 置否）；
 * ③ 状态机单向不可逆（归档后不能改回进行中）；
 * ④ 归档只读（归档周期禁止编辑）；
 * ⑤ 20261106 起加验自动留痕：周期的每次写都必须在变更表里留下可检索的那一行。
 */
@Tag("dev")
@DisplayName("周期应用服务")
class CycleApplicationServiceTest {

    private StubCycleRepository repository;
    private OkrTestChangeRecorder changeTrace;
    private CycleApplicationService service;

    @BeforeEach
    void setUp() {
        repository = new StubCycleRepository();
        changeTrace = new OkrTestChangeRecorder();
        service = new CycleApplicationService(repository, changeTrace.recorder());
    }

    private FeOkrCycle newCycle(String name, LocalDate start, LocalDate end) {
        FeOkrCycle cycle = new FeOkrCycle();
        cycle.setCycleName(name);
        cycle.setCycleType("quarter");
        cycle.setStartDate(start);
        cycle.setEndDate(end);
        cycle.setStatus(CycleStatusEnum.DRAFT.getCode());
        cycle.setIsCurrent("0");
        cycle.setDelFlag("0");
        return cycle;
    }

    @Nested
    @DisplayName("创建周期")
    class Create {

        @Test
        @DisplayName("创建时自动推算周次：2026-01-01 ~ 2026-03-31 → 13 周（向上取整）")
        void calcWeekCount() {
            Long id = service.create(newCycle("2026Q1", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31)));
            assertNotNull(id);
            FeOkrCycle saved = repository.selectById(id);
            // 90 天 / 7 = 12.857 → 向上取整 13
            assertEquals(13, saved.getWeekCount());
        }

        @Test
        @DisplayName("单日周期算 1 周，不是 0 周")
        void singleDayIsOneWeek() {
            Long id = service.create(newCycle("单日", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 1)));
            assertEquals(1, repository.selectById(id).getWeekCount());
        }

        @Test
        @DisplayName("结束日早于开始日 → 拒绝创建并给出中文提示")
        void endBeforeStartRejected() {
            ServiceException ex = assertThrows(ServiceException.class, () ->
                    service.create(newCycle("倒挂", LocalDate.of(2026, 3, 31), LocalDate.of(2026, 1, 1))));
            assertTrue(ex.getMessage().contains("结束日期"), "提示应说明是日期区间问题，实际：" + ex.getMessage());
        }

        @Test
        @DisplayName("名称重复 → 拒绝创建（周期名是人工识别入口，重名会让人选错周期）")
        void duplicateNameRejected() {
            service.create(newCycle("2026Q1", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31)));
            assertThrows(ServiceException.class, () ->
                    service.create(newCycle("2026Q1", LocalDate.of(2026, 4, 1), LocalDate.of(2026, 6, 30))));
        }

        @Test
        @DisplayName("名称为空白 → 拒绝")
        void blankNameRejected() {
            assertThrows(ServiceException.class, () ->
                    service.create(newCycle("   ", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31))));
        }
    }

    @Nested
    @DisplayName("当前周期唯一性")
    class CurrentCycle {

        @Test
        @DisplayName("设 B 为当前 → A 自动被置否，全表至多一个 is_current=1")
        void onlyOneCurrent() {
            Long idA = service.create(newCycle("Q1", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31)));
            Long idB = service.create(newCycle("Q2", LocalDate.of(2026, 4, 1), LocalDate.of(2026, 6, 30)));

            service.setCurrent(idA);
            service.setCurrent(idB);

            assertEquals("0", repository.selectById(idA).getIsCurrent(), "旧的当前周期必须被置否");
            assertEquals("1", repository.selectById(idB).getIsCurrent());
            assertEquals(idB, service.currentCycleId());
        }
    }

    @Nested
    @DisplayName("状态机")
    class StateMachine {

        @Test
        @DisplayName("draft → active → scoring → archived 逐级放行")
        void stepByStep() {
            Long id = service.create(newCycle("Q1", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31)));
            service.changeStatus(id, CycleStatusEnum.ACTIVE);
            assertEquals(CycleStatusEnum.ACTIVE.getCode(), repository.selectById(id).getStatus());
            service.changeStatus(id, CycleStatusEnum.SCORING);
            service.changeStatus(id, CycleStatusEnum.ARCHIVED);
            assertEquals(CycleStatusEnum.ARCHIVED.getCode(), repository.selectById(id).getStatus());
        }

        @Test
        @DisplayName("跳级流转（draft → scoring）被拒")
        void skipRejected() {
            Long id = service.create(newCycle("Q1", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31)));
            assertThrows(ServiceException.class, () -> service.changeStatus(id, CycleStatusEnum.SCORING));
        }

        @Test
        @DisplayName("回退流转（archived → active）被拒——历史不可篡改")
        void rollbackRejected() {
            Long id = service.create(newCycle("Q1", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31)));
            service.changeStatus(id, CycleStatusEnum.ACTIVE);
            service.changeStatus(id, CycleStatusEnum.SCORING);
            service.changeStatus(id, CycleStatusEnum.ARCHIVED);
            assertThrows(ServiceException.class, () -> service.changeStatus(id, CycleStatusEnum.ACTIVE));
        }
    }

    @Nested
    @DisplayName("归档只读")
    class ArchivedReadOnly {

        @Test
        @DisplayName("归档周期禁止编辑")
        void editRejected() {
            Long id = service.create(newCycle("Q1", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31)));
            service.changeStatus(id, CycleStatusEnum.ACTIVE);
            service.changeStatus(id, CycleStatusEnum.SCORING);
            service.changeStatus(id, CycleStatusEnum.ARCHIVED);

            FeOkrCycle toEdit = repository.selectById(id);
            toEdit.setCycleName("改名");
            ServiceException ex = assertThrows(ServiceException.class, () -> service.update(toEdit));
            assertTrue(ex.getMessage().contains("归档"), "提示应说明周期已归档，实际：" + ex.getMessage());
        }
    }

    @Nested
    @DisplayName("自动留痕")
    class ChangeTrace {

        @Test
        @DisplayName("新建周期留一行 create，前后值只有一侧有值")
        void createTraced() {
            Long id = service.create(newCycle("2026Q1", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31)));

            List<FeOkrChangeLog> rows = changeTrace.rowsFor("cycle", id);
            assertEquals(1, rows.size());
            assertEquals("create", rows.getFirst().getAction());
            assertNull(rows.getFirst().getBeforeValue());
            assertTrue(rows.getFirst().getAfterValue().contains("2026Q1"), "快照应能还原当时的周期内容");
            assertEquals(id, rows.getFirst().getCycleId(), "周期自身的变更，cycle_id 就是它自己");
        }

        @Test
        @DisplayName("改名称只留被改的那个字段，不给整对象抄一份")
        void updateTracesOnlyChangedField() {
            Long id = service.create(newCycle("2026Q1", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31)));
            changeTrace.clear();

            FeOkrCycle form = formOf(id);
            form.setCycleName("2026 第一季度");
            service.update(form);

            List<FeOkrChangeLog> rows = changeTrace.rowsFor("cycle", id);
            assertEquals(List.of("cycleName"), changeTrace.fields("cycle", id));
            assertEquals("update", rows.getFirst().getAction());
            assertEquals("\"2026Q1\"", rows.getFirst().getBeforeValue(), "标量必须编码成合法 JSON 才能落 jsonb 列");
            assertEquals("\"2026 第一季度\"", rows.getFirst().getAfterValue());
        }

        @Test
        @DisplayName("改结束日期连带留 week_count：周次是打卡日历的分母，它变了必须看得见")
        void dateChangeAlsoTracesWeekCount() {
            Long id = service.create(newCycle("2026Q1", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31)));
            changeTrace.clear();

            FeOkrCycle form = formOf(id);
            form.setEndDate(LocalDate.of(2026, 4, 6));
            service.update(form);

            assertTrue(changeTrace.fields("cycle", id).containsAll(List.of("endDate", "weekCount")),
                    "实际留痕字段：" + changeTrace.fields("cycle", id));
            assertEquals(14, repository.selectById(id).getWeekCount());
        }

        @Test
        @DisplayName("一个字没改的保存不留痕：审计里堆满假变更，真变更就找不到了")
        void unchangedSaveLeavesNoTrace() {
            Long id = service.create(newCycle("2026Q1", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31)));
            changeTrace.clear();

            service.update(formOf(id));

            assertEquals(0, changeTrace.rowsFor("cycle", id).size());
        }

        @Test
        @DisplayName("状态流转单独归类为 status_change，且原因写成人类可读的「草稿 → 进行中」")
        void statusChangeTracedAsEvent() {
            Long id = service.create(newCycle("2026Q1", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31)));
            changeTrace.clear();

            service.changeStatus(id, CycleStatusEnum.ACTIVE);

            List<FeOkrChangeLog> rows = changeTrace.rowsFor("cycle", id);
            assertEquals(1, rows.size());
            assertEquals("status_change", rows.getFirst().getAction());
            assertEquals("\"draft\"", rows.getFirst().getBeforeValue());
            assertEquals("\"active\"", rows.getFirst().getAfterValue());
            assertEquals("周期状态：草稿 → 进行中", rows.getFirst().getChangeReason());
        }

        @Test
        @DisplayName("设为当前周期留 is_current 一行，原因固定为「设为当前周期」")
        void setCurrentTraced() {
            Long id = service.create(newCycle("2026Q1", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31)));
            changeTrace.clear();

            service.setCurrent(id);

            assertEquals(List.of("isCurrent"), changeTrace.fields("cycle", id));
            assertEquals("设为当前周期", changeTrace.rowsFor("cycle", id).getFirst().getChangeReason());
        }

        @Test
        @DisplayName("已经是当前周期时重复设当前不产生留痕：没有变化就没有事实可记")
        void repeatedSetCurrentLeavesNoTrace() {
            Long id = service.create(newCycle("2026Q1", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31)));
            service.setCurrent(id);
            changeTrace.clear();

            service.setCurrent(id);

            assertEquals(0, changeTrace.rowsFor("cycle", id).size());
        }

        @Test
        @DisplayName("删除留一行 delete，且只保留改动前快照")
        void deleteTraced() {
            Long id = service.create(newCycle("2026Q1", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31)));
            changeTrace.clear();

            service.remove(id);

            List<FeOkrChangeLog> rows = changeTrace.rowsFor("cycle", id);
            assertEquals(1, rows.size());
            assertEquals("delete", rows.getFirst().getAction());
            assertNotNull(rows.getFirst().getBeforeValue());
            assertNull(rows.getFirst().getAfterValue());
        }

        @Test
        @DisplayName("归档被拦下的写操作不留痕：没发生的事不能进审计")
        void rejectedWriteLeavesNoTrace() {
            Long id = service.create(newCycle("2026Q1", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31)));
            service.changeStatus(id, CycleStatusEnum.ACTIVE);
            service.changeStatus(id, CycleStatusEnum.SCORING);
            service.changeStatus(id, CycleStatusEnum.ARCHIVED);
            changeTrace.clear();

            FeOkrCycle form = formOf(id);
            form.setCycleName("改名");
            assertThrows(ServiceException.class, () -> service.update(form));

            assertEquals(0, changeTrace.rowsFor("cycle", id).size());
        }
    }

    /**
     * 从库里当前值拼一份「表单」实体。
     *
     * <p>20261106-chenweihua：不能直接拿仓储里的实例改完再传回去——本测试的替身仓储返回的是
     * <b>同一个对象</b>，改它就等于改了「改动前」的那份，留痕器取到的 before 快照已经是新值，
     * diff 永远为空，留痕测试会假绿。真实仓储每次 select 都新建对象，所以必须按真实契约传副本。
     */
    private FeOkrCycle formOf(Long id) {
        FeOkrCycle exist = repository.selectById(id);
        FeOkrCycle form = new FeOkrCycle();
        form.setId(exist.getId());
        form.setCycleName(exist.getCycleName());
        form.setCycleCode(exist.getCycleCode());
        form.setCycleType(exist.getCycleType());
        form.setStartDate(exist.getStartDate());
        form.setEndDate(exist.getEndDate());
        form.setDeptId(exist.getDeptId());
        form.setRemark(exist.getRemark());
        return form;
    }

    /**
     * 内存替身仓储。
     * 20261010-chenweihua：本测试只验业务规则，不验 SQL；用替身而非 Mockito mock
     * 是为了让「设当前周期后旧的那条真的被改了」这类状态变化可断言。
     */
    private static class StubCycleRepository implements FeOkrCycleRepository {

        private final List<FeOkrCycle> store = new ArrayList<>();
        private long seq = 1;

        @Override
        public FeOkrCycle selectById(Long id) {
            return store.stream().filter(c -> c.getId().equals(id)).findFirst().orElse(null);
        }

        @Override
        public FeOkrCycle selectCurrent() {
            return store.stream().filter(c -> "1".equals(c.getIsCurrent())).findFirst().orElse(null);
        }

        @Override
        public org.flowengine.okr.domain.common.PageResult<FeOkrCycle> selectPage(int pageNum, int pageSize, String status, String keyword) {
            return org.flowengine.okr.domain.common.PageResult.of(List.copyOf(store), store.size(), pageNum, pageSize);
        }

        @Override
        public List<FeOkrCycle> selectAll() {
            return List.copyOf(store);
        }

        @Override
        public Long insert(FeOkrCycle cycle) {
            cycle.setId(seq++);
            store.add(cycle);
            return cycle.getId();
        }

        @Override
        public int update(FeOkrCycle cycle) {
            FeOkrCycle exist = selectById(cycle.getId());
            if (exist == null) {
                return 0;
            }
            store.set(store.indexOf(exist), cycle);
            return 1;
        }

        @Override
        public int deleteById(Long id) {
            FeOkrCycle exist = selectById(id);
            if (exist == null) {
                return 0;
            }
            exist.setDelFlag("1");
            return 1;
        }

        @Override
        public int clearCurrentExcept(Long keepId) {
            int n = 0;
            for (FeOkrCycle c : store) {
                if ("1".equals(c.getIsCurrent()) && (keepId == null || !c.getId().equals(keepId))) {
                    c.setIsCurrent("0");
                    n++;
                }
            }
            return n;
        }
    }
}
