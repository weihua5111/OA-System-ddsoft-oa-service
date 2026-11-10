package org.flowengine.okr.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.okr.application.support.OkrTestChangeRecorder;
import org.flowengine.okr.domain.entity.FeOkrChangeLog;
import org.flowengine.okr.domain.entity.FeOkrCycle;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;
import org.flowengine.okr.domain.entity.FeOkrObjective;
import org.flowengine.okr.domain.repository.FeOkrCycleRepository;
import org.flowengine.okr.domain.repository.FeOkrKeyResultRepository;
import org.flowengine.okr.domain.repository.FeOkrObjectiveRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;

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
    private StubCycleRepository cycleRepository;
    private OkrTestChangeRecorder changeTrace;
    /**
     * 计划层的桩：KR 删除要级联清理计划与任务关联（20261110-chenweihua 审计 B3），
     * 这里只关心「有没有调 removeByKr」，计划层自身行为由 PlanApplicationServiceTest 覆盖。
     */
    private PlanApplicationService planService;
    private KeyResultApplicationService service;

    /**
     * 新建 KR 有一道「仅目标负责人或参与人」的闸门，它读的是 {@code LoginHelper}。
     *
     * <p>20261110-chenweihua：单测没有 SaToken 上下文，取到的登录人是 null，
     * 于是本类所有走 {@code create()} 的用例都在闸门处被拒，报的是「未获取到登录用户」
     * 而不是各条用例本来要验证的那条规则（归档只读、留痕字段、进度推算…全被同一条挡住）。
     * 这里把登录人固定成 1 号目标的负责人 100，让每条用例回到自己的命题上；
     * 闸门本身由下面的 {@code CreatePermission} 那组用例专门覆盖，不会因为这里给了登录人就漏测。
     *
     * <p>桩放在 {@link #setUp()} 内部而不是单独的 {@code @BeforeEach}：同一个类里两个
     * {@code @BeforeEach} 的执行顺序不保证，而本类的 {@code setUp()} 会建目标与周期，
     * 顺序颠倒时并不影响，但没必要留这个不确定性。
     */
    private MockedStatic<LoginHelper> loginHelper;

    @BeforeEach
    void setUp() {
        loginHelper = mockStatic(LoginHelper.class);
        loginHelper.when(LoginHelper::getUserId).thenReturn(100L);
        krRepository = new StubKrRepository();
        objectiveRepository = new StubObjectiveRepository();
        cycleRepository = new StubCycleRepository();
        objectiveRepository.insert(newObjective(1L));
        cycleRepository.insert(newCycle(1L, "active"));
        changeTrace = new OkrTestChangeRecorder();
        // 20261010-chenweihua：本类测的是 KR 写路径（进度三值推算、任务完成≠KR 达成），
        // 数据权限不该干扰它们，故注入 ALL 档位的 Resolver——相当于「有全公司权限的人」。
        // 数据权限自身的接线由 KeyResultDataScopeTest 单独覆盖。
        // 最后一个参数是计划层服务：createWithPlans 走真实现（见 PlanApplicationServiceTest），
        // 本类只用到「删 KR 时是否级联清理计划」这一条，故给 Mockito 桩。
        planService = mock(PlanApplicationService.class);
        // 末位是目标服务：KR 读路径统一走「目标六档可读 ⇒ KR 可读」，本类是 ALL 档位，不参与命题
        service = new KeyResultApplicationService(krRepository, objectiveRepository, cycleRepository,
                Scopes.permissive(), changeTrace.recorder(), planService, Scopes.ignoreVisibility());
    }

    /** 静态桩必须逐条用例关闭，否则会泄漏到同一次构建里的其它测试类 */
    @AfterEach
    void tearDown() {
        loginHelper.close();
    }

    private FeOkrCycle newCycle(Long id, String status) {
        FeOkrCycle c = new FeOkrCycle();
        c.setId(id);
        c.setCycleName("2026 Q4");
        c.setStatus(status);
        c.setDelFlag("0");
        return c;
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

    /**
     * 归档只读收口（方案 §4 M1「归档后全周期只读」）。
     *
     * <p>20261010-chenweihua：这组用例是<b>补漏</b>来的。原先归档守卫只写在
     * CycleApplicationService（周期自身）与 ObjectiveApplicationService（目标）上，
     * 而 KR 的 create/update/remove/calcAndFillProgress 四个写方法一个守卫都没有 ——
     * 归档周期下的 KR 可以被随意改标题、改目标值，甚至再补一次打卡把进度改掉，
     * 「历史季度不可篡改」这句话在当时是不成立的。
     *
     * <p>判据是「写操作是否经过本服务」而非「前端有没有灰掉按钮」：
     * 前端禁用只挡正常点击，接口依旧可以被直接调用。
     */
    @Nested
    @DisplayName("归档只读收口")
    class ArchiveReadOnly {

        private void archiveCycle() {
            cycleRepository.selectById(1L).setStatus("archived");
        }

        @Test
        @DisplayName("归档周期下新建 KR → 拒绝")
        void createRejectedWhenArchived() {
            archiveCycle();
            ServiceException ex = assertThrows(ServiceException.class, () ->
                    service.create(newKr("KR1", BigDecimal.ZERO, new BigDecimal("100"))));
            assertTrue(ex.getMessage().contains("归档"), "实际：" + ex.getMessage());
        }

        @Test
        @DisplayName("归档周期下修改 KR → 拒绝（含标题等任意字段）")
        void updateRejectedWhenArchived() {
            Long id = service.create(newKr("KR1", BigDecimal.ZERO, new BigDecimal("100")));
            archiveCycle();
            FeOkrKeyResult edit = newKr("改过的标题", BigDecimal.ZERO, new BigDecimal("200"));
            edit.setId(id);
            ServiceException ex = assertThrows(ServiceException.class, () -> service.update(edit));
            assertTrue(ex.getMessage().contains("归档"), "实际：" + ex.getMessage());
            assertEquals("KR1", krRepository.selectById(id).getTitle(), "标题不应被改动");
        }

        @Test
        @DisplayName("归档周期下删除 KR → 拒绝")
        void removeRejectedWhenArchived() {
            Long id = service.create(newKr("KR1", BigDecimal.ZERO, new BigDecimal("100")));
            archiveCycle();
            assertThrows(ServiceException.class, () -> service.remove(id));
            assertEquals("0", krRepository.selectById(id).getDelFlag(), "不应被逻辑删除");
        }

        @Test
        @DisplayName("归档周期下打卡回填进度 → 拒绝（这是最危险的一条：改了进度分数就变了）")
        void calcProgressRejectedWhenArchived() {
            Long id = service.create(newKr("KR1", BigDecimal.ZERO, new BigDecimal("100")));
            archiveCycle();
            ServiceException ex = assertThrows(ServiceException.class, () ->
                    service.calcAndFillProgress(id, new BigDecimal("100")));
            assertTrue(ex.getMessage().contains("归档"), "实际：" + ex.getMessage());
            assertEquals(0, krRepository.selectById(id).getProgress(), "进度不应被回填");
        }

        @Test
        @DisplayName("归档周期下只读查询仍放行（归档只挡写，不挡看）")
        void readStillAllowedWhenArchived() {
            Long id = service.create(newKr("KR1", BigDecimal.ZERO, new BigDecimal("100")));
            archiveCycle();
            assertNotNull(service.detail(id));
            assertEquals(1, service.listByObjective(1L).size());
        }

        @Test
        @DisplayName("周期不存在 → 拒绝（不能因为取不到状态就默认放行）")
        void createRejectedWhenCycleMissing() {
            cycleRepository.clear();
            assertThrows(ServiceException.class, () ->
                    service.create(newKr("KR1", BigDecimal.ZERO, new BigDecimal("100"))));
        }
    }

    @Nested
    @DisplayName("自动留痕（M7）")
    class ChangeTrace {

        @Test
        @DisplayName("新建 KR 留 create 一行")
        void createTraced() {
            Long id = service.create(newKr("营收达到 100 万", new BigDecimal("0"), new BigDecimal("100")));

            List<FeOkrChangeLog> rows = changeTrace.rowsFor("key_result", id);
            assertEquals(1, rows.size());
            assertEquals("create", rows.getFirst().getAction());
            assertEquals(1L, rows.getFirst().getCycleId().longValue());
        }

        @Test
        @DisplayName("改目标值留 target_value 一行；连带重算的 progress 刻意不进留痕")
        void targetChangeTracedWithoutProgress() {
            Long id = service.create(newKr("KR1", new BigDecimal("0"), new BigDecimal("100")));
            changeTrace.clear();

            FeOkrKeyResult form = formOf(id);
            form.setTargetValue(new BigDecimal("200"));
            service.update(form);

            assertEquals(List.of("targetValue"), changeTrace.fields("key_result", id),
                    "progress 是派生三值，进留痕就等于承认有人能手改进度（红线）");
        }

        @Test
        @DisplayName("数值 8500.0000 改成 8500 不算变更：按 equals 判会留一堆假改动")
        void sameNumberIsNotAChange() {
            Long id = service.create(newKr("KR1", new BigDecimal("0"), new BigDecimal("8500.0000")));
            changeTrace.clear();

            FeOkrKeyResult form = formOf(id);
            form.setTargetValue(new BigDecimal("8500"));
            service.update(form);

            assertEquals(0, changeTrace.rowsFor("key_result", id).size());
        }

        @Test
        @DisplayName("编辑类动作没有业务原因时，原因退化为字段级描述且绝不留空")
        void autoReasonDescribesField() {
            Long id = service.create(newKr("KR1", new BigDecimal("0"), new BigDecimal("100")));
            changeTrace.clear();

            FeOkrKeyResult form = formOf(id);
            form.setStartValue(new BigDecimal("10"));
            service.update(form);

            assertTrue(changeTrace.rowsFor("key_result", id).getFirst().getChangeReason().contains("startValue"),
                    "无业务原因时退化为字段级描述");
        }

        @Test
        @DisplayName("删除 KR：先级联清理计划与任务关联，再留 delete 一行")
        void deleteTraced() {
            Long id = service.create(newKr("KR1", new BigDecimal("0"), new BigDecimal("100")));
            changeTrace.clear();

            service.remove(id);

            // 审计 B3：fe_okr_plan / fe_okr_task_link 与 KR 之间没有外键，漏级联不会报错，
            // 只会留下一堆「所属 KR 已消失」的行继续参与打卡候选与统计聚合。
            verify(planService).removeByKr(id);
            List<FeOkrChangeLog> rows = changeTrace.rowsFor("key_result", id);
            assertEquals(1, rows.size());
            assertEquals("delete", rows.getFirst().getAction());
            assertNotNull(rows.getFirst().getBeforeValue());
        }
    }

    /**
     * 新建闸门「仅目标负责人或参与人可新建 KR」的专门覆盖。
     *
     * <p>20261110-chenweihua：这道闸门在 ef0cf8ec 落进主流程时没有配套用例，
     * 结果是本类所有 create() 用例先在闸门处被拦、报的却是登录人问题（见 {@code loginHelper} 注释）。
     * 「负责人放行」这条由各用例默认登录人（100 = 1 号目标负责人）已经覆盖，这里补齐另外三面。
     */
    @Nested
    @DisplayName("新建闸门：仅目标负责人或参与人")
    class CreatePermission {

        @Test
        @DisplayName("目标参与人可新建（负责人一个人扛不下所有 KR）")
        void participantCanCreate() {
            // 名单格式跟前端人员选择器一致：id 用字符串承载（雪花 id 超出 JS 安全整数范围）
            objectiveRepository.selectById(1L).setParticipantJson("[{\"id\":\"101\",\"name\":\"李四\"}]");
            loginHelper.when(LoginHelper::getUserId).thenReturn(101L);

            assertNotNull(service.create(newKr("KR1", BigDecimal.ZERO, new BigDecimal("100"))));
        }

        @Test
        @DisplayName("🔴 既不是负责人也不在参与人名单 → 拒绝，且 KR 没落库")
        void outsiderRejected() {
            loginHelper.when(LoginHelper::getUserId).thenReturn(999L);

            ServiceException ex = assertThrows(ServiceException.class, () ->
                    service.create(newKr("KR1", BigDecimal.ZERO, new BigDecimal("100"))));
            assertTrue(ex.getMessage().contains("负责人或参与人"), "实际：" + ex.getMessage());
            assertEquals(0, krRepository.store.size(), "被拒的写不能留下数据");
        }

        @Test
        @DisplayName("🔴 取不到登录人 → 拒绝（匿名请求不能默认放行）")
        void noLoginRejected() {
            loginHelper.when(LoginHelper::getUserId).thenReturn(null);

            ServiceException ex = assertThrows(ServiceException.class, () ->
                    service.create(newKr("KR1", BigDecimal.ZERO, new BigDecimal("100"))));
            assertTrue(ex.getMessage().contains("登录"), "实际：" + ex.getMessage());
        }
    }

    /**
     * 按更新入参契约拼一份「表单」实体。
     *
     * <p>20261106-chenweihua：不能直接改仓储取出的实例——替身仓储返回同一个对象，
     * 改它等于把「改动前」一起改了，留痕 diff 永远为空，测试会假绿。
     */
    private FeOkrKeyResult formOf(Long id) {
        FeOkrKeyResult exist = krRepository.selectById(id);
        FeOkrKeyResult form = new FeOkrKeyResult();
        form.setId(exist.getId());
        form.setTitle(exist.getTitle());
        form.setDescription(exist.getDescription());
        form.setMetricType(exist.getMetricType());
        form.setKrType(exist.getKrType());
        form.setDirection(exist.getDirection());
        form.setUnit(exist.getUnit());
        form.setStartValue(exist.getStartValue());
        form.setTargetValue(exist.getTargetValue());
        form.setOwnerId(exist.getOwnerId());
        form.setWeight(exist.getWeight());
        form.setSortOrder(exist.getSortOrder());
        return form;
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
                int p, int s, Long c, Long ow, Long d, String st, String kw,
                Long scopeUserId, java.util.Collection<Long> collaboratorObjectiveIds) {
            return org.flowengine.okr.domain.common.PageResult.empty(p, s);
        }
        @Override public Long insert(FeOkrObjective o) { store.add(o); return o.getId(); }
        @Override public int update(FeOkrObjective o) { return 1; }
        @Override public int deleteById(Long id) { return 1; }
        @Override public long countByCycleAndOwner(Long cycleId, Long ownerId) { return 0; }
        @Override public List<Long> selectDistinctDeptIds() { return List.of(); }
    }

    private static class StubCycleRepository implements FeOkrCycleRepository {
        private final List<FeOkrCycle> store = new ArrayList<>();
        void clear() { store.clear(); }
        @Override public FeOkrCycle selectById(Long id) {
            return store.stream().filter(c -> c.getId().equals(id)).findFirst().orElse(null);
        }
        @Override public FeOkrCycle selectCurrent() { return null; }
        @Override public List<FeOkrCycle> selectAll() { return List.copyOf(store); }
        @Override public org.flowengine.okr.domain.common.PageResult<FeOkrCycle> selectPage(
                int p, int s, String st, String kw) {
            return org.flowengine.okr.domain.common.PageResult.of(List.copyOf(store), store.size(), p, s);
        }
        @Override public Long insert(FeOkrCycle c) { store.add(c); return c.getId(); }
        @Override public int update(FeOkrCycle c) { return 1; }
        @Override public int deleteById(Long id) { return 1; }
        @Override public int clearCurrentExcept(Long id) { return 1; }
    }
}
