package org.flowengine.okr.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;
import org.flowengine.okr.domain.entity.FeOkrObjective;
import org.flowengine.okr.domain.repository.FeOkrKeyResultRepository;
import org.flowengine.okr.domain.repository.FeOkrObjectiveRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 关键结果服务测试。
 * 20261010-chenweihua：覆盖方案 §4 M3 的 9 项里最关键的三条：
 * ① <b>基线必填</b>（方案 §4 M4）——不填基线则任何进步都算达成，评分失去意义；
 * ② <b>4 种指标类型的方向默认值</b>——decrease 型不显式声明方向会算出反的进度；
 * ③ <b>进度由三值推算，不接受外部直接赋值</b>——这是「任务完成 ≠ KR 达成」红线的守卫点。
 */
@Tag("dev")
@DisplayName("关键结果应用服务")
class KeyResultApplicationServiceTest {

    private StubKrRepository krRepository;
    private StubObjectiveRepository objectiveRepository;
    private KeyResultApplicationService service;

    @BeforeEach
    void setUp() {
        krRepository = new StubKrRepository();
        objectiveRepository = new StubObjectiveRepository();
        objectiveRepository.insert(newObjective(1L));
        service = new KeyResultApplicationService(krRepository, objectiveRepository);
    }

    private FeOkrObjective newObjective(Long id) {
        FeOkrObjective o = new FeOkrObjective();
        o.setId(id);
        o.setCycleId(1L);
        o.setTitle("提升营收");
        o.setOwnerId(100L);
        o.setLevel(1);
        o.setParentId(0L);
        o.setDelFlag("0");
        return o;
    }

    private FeOkrKeyResult newKr(String title, BigDecimal start, BigDecimal target) {
        FeOkrKeyResult k = new FeOkrKeyResult();
        k.setObjectiveId(1L);
        k.setCycleId(1L);
        k.setTitle(title);
        k.setMetricType("numeric");
        k.setDirection("increase");
        k.setStartValue(start);
        k.setTargetValue(target);
        k.setOwnerId(100L);
        k.setDelFlag("0");
        return k;
    }

    @Nested
    @DisplayName("基线必填")
    class BaselineRequired {

        @Test
        @DisplayName("数值型缺基线 → 拒绝（不填基线则任何进步都算达成）")
        void startRequired() {
            ServiceException ex = assertThrows(ServiceException.class, () ->
                    service.create(newKr("KR1", null, new BigDecimal("100"))));
            assertTrue(ex.getMessage().contains("基线"), "提示应指明缺基线，实际：" + ex.getMessage());
        }

        @Test
        @DisplayName("数值型缺目标值 → 拒绝")
        void targetRequired() {
            assertThrows(ServiceException.class, () ->
                    service.create(newKr("KR1", BigDecimal.ZERO, null)));
        }

        @Test
        @DisplayName("里程碑型允许无数值三值（它没有数值）")
        void milestoneNoValues() {
            FeOkrKeyResult k = newKr("上线", null, null);
            k.setMetricType("milestone");
            Long id = service.create(k);
            assertNotNull(id);
        }

        @Test
        @DisplayName("基线等于目标 → 拒绝（分母为 0，永远算不出分）")
        void startEqualsTarget() {
            ServiceException ex = assertThrows(ServiceException.class, () ->
                    service.create(newKr("KR1", new BigDecimal("100"), new BigDecimal("100"))));
            assertTrue(ex.getMessage().contains("基线"), "实际：" + ex.getMessage());
        }
    }

    @Nested
    @DisplayName("指标类型与方向")
    class MetricAndDirection {

        @Test
        @DisplayName("成本类 decrease 型：基线与目标倒挂校验通过（100 → 20）")
        void decreaseValid() {
            FeOkrKeyResult k = newKr("降成本", new BigDecimal("100"), new BigDecimal("20"));
            k.setDirection("decrease");
            assertNotNull(service.create(k));
        }

        @Test
        @DisplayName("decrease 型但基线低于目标（方向填反）→ 拒绝")
        void decreaseWithInvertedValues() {
            FeOkrKeyResult k = newKr("降成本", new BigDecimal("20"), new BigDecimal("100"));
            k.setDirection("decrease");
            assertThrows(ServiceException.class, () -> service.create(k));
        }

        @Test
        @DisplayName("非法指标类型 → 拒绝")
        void invalidMetricType() {
            FeOkrKeyResult k = newKr("KR1", BigDecimal.ZERO, new BigDecimal("100"));
            k.setMetricType("unknown");
            assertThrows(ServiceException.class, () -> service.create(k));
        }
    }

    @Nested
    @DisplayName("进度只由三值推算（核心红线）")
    class ProgressDerived {

        @Test
        @DisplayName("创建后进度由三值算出，忽略传入的 progress 字段")
        void progressIgnoredOnCreate() {
            FeOkrKeyResult k = newKr("KR1", BigDecimal.ZERO, new BigDecimal("100"));
            k.setProgress(999);  // 外部乱传，应被忽略
            Long id = service.create(k);
            assertEquals(0, krRepository.selectById(id).getProgress(), "创建时无当前值，进度应为 0");
        }

        @Test
        @DisplayName("设置 currentValue 后进度按公式推算：50/100 → 50%")
        void progressCalc() {
            Long id = service.create(newKr("KR1", BigDecimal.ZERO, new BigDecimal("100")));
            service.calcAndFillProgress(id, new BigDecimal("50"));
            assertEquals(50, krRepository.selectById(id).getProgress());
        }

        @Test
        @DisplayName("倒挂（当前低于基线）→ 进度 0，不出负值")
        void progressFloor() {
            Long id = service.create(newKr("KR1", new BigDecimal("50"), new BigDecimal("100")));
            service.calcAndFillProgress(id, new BigDecimal("10"));
            assertEquals(0, krRepository.selectById(id).getProgress());
        }
    }

    @Nested
    @DisplayName("归属校验")
    class Ownership {

        @Test
        @DisplayName("挂到不存在的目标 → 拒绝")
        void objectiveNotFound() {
            FeOkrKeyResult k = newKr("KR1", BigDecimal.ZERO, new BigDecimal("100"));
            k.setObjectiveId(999L);
            assertThrows(ServiceException.class, () -> service.create(k));
        }

        @Test
        @DisplayName("KR 负责人为空 → 拒绝")
        void ownerRequired() {
            FeOkrKeyResult k = newKr("KR1", BigDecimal.ZERO, new BigDecimal("100"));
            k.setOwnerId(null);
            assertThrows(ServiceException.class, () -> service.create(k));
        }
    }

    // ---------------- 内存替身 ----------------

    private static class StubKrRepository implements FeOkrKeyResultRepository {
        private final List<FeOkrKeyResult> store = new ArrayList<>();
        private long seq = 1;
        @Override public FeOkrKeyResult selectById(Long id) {
            return store.stream().filter(k -> k.getId().equals(id)).findFirst().orElse(null);
        }
        @Override public List<FeOkrKeyResult> selectByIds(java.util.Collection<Long> ids) {
            return store.stream().filter(k -> ids.contains(k.getId())).toList();
        }
        @Override public List<FeOkrKeyResult> selectByObjectiveId(Long objectiveId) {
            return store.stream().filter(k -> objectiveId.equals(k.getObjectiveId())).toList();
        }
        @Override public List<FeOkrKeyResult> selectByObjectiveIds(java.util.Collection<Long> ids) {
            return store.stream().filter(k -> ids.contains(k.getObjectiveId())).toList();
        }
        @Override public List<FeOkrKeyResult> selectByCycleId(Long cycleId) {
            return store.stream().filter(k -> cycleId.equals(k.getCycleId())).toList();
        }
        @Override public org.flowengine.okr.domain.common.PageResult<FeOkrKeyResult> selectPage(
                int p, int s, Long c, Long o, Long ow, String st, String kw) {
            return org.flowengine.okr.domain.common.PageResult.of(List.copyOf(store), store.size(), p, s);
        }
        @Override public Long insert(FeOkrKeyResult k) { k.setId(seq++); store.add(k); return k.getId(); }
        @Override public int update(FeOkrKeyResult k) {
            FeOkrKeyResult e = selectById(k.getId());
            if (e == null) { return 0; }
            store.set(store.indexOf(e), k); return 1;
        }
        @Override public int deleteById(Long id) {
            FeOkrKeyResult e = selectById(id);
            if (e == null) { return 0; }
            e.setDelFlag("1"); return 1;
        }
        @Override public long countByObjectiveId(Long objectiveId) { return selectByObjectiveId(objectiveId).size(); }
    }

    private static class StubObjectiveRepository implements FeOkrObjectiveRepository {
        private final List<FeOkrObjective> store = new ArrayList<>();
        @Override public FeOkrObjective selectById(Long id) {
            return store.stream().filter(o -> o.getId().equals(id)).findFirst().orElse(null);
        }
        @Override public List<FeOkrObjective> selectByIds(java.util.Collection<Long> ids) {
            return store.stream().filter(o -> ids.contains(o.getId())).toList();
        }
        @Override public List<FeOkrObjective> selectByCycleId(Long cycleId) {
            return store.stream().filter(o -> cycleId.equals(o.getCycleId())).toList();
        }
        @Override public List<FeOkrObjective> selectByCycleAndOwner(Long cycleId, Long ownerId) { return List.of(); }
        @Override public List<FeOkrObjective> selectByCycleAndDept(Long cycleId, java.util.Collection<Long> deptIds) { return List.of(); }
        @Override public List<FeOkrObjective> selectByParentId(Long parentId) { return List.of(); }
        @Override public org.flowengine.okr.domain.common.PageResult<FeOkrObjective> selectPage(
                int p, int s, Long c, Long ow, Long d, String st, String kw) {
            return org.flowengine.okr.domain.common.PageResult.empty(p, s);
        }
        @Override public Long insert(FeOkrObjective o) { store.add(o); return o.getId(); }
        @Override public int update(FeOkrObjective o) { return 1; }
        @Override public int deleteById(Long id) { return 1; }
        @Override public long countByCycleAndOwner(Long cycleId, Long ownerId) { return 0; }
    }
}
