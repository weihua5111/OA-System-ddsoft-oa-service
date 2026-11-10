package org.flowengine.okr.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.service.UserService;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.okr.application.cmd.OkrPlanCmd;
import org.flowengine.okr.application.support.OkrTestChangeRecorder;
import org.flowengine.okr.domain.entity.FeOkrCycle;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;
import org.flowengine.okr.domain.entity.FeOkrObjective;
import org.flowengine.okr.domain.entity.FeOkrPlan;
import org.flowengine.okr.domain.entity.FeOkrTaskLink;
import org.flowengine.okr.domain.gateway.OkrTaskBriefDTO;
import org.flowengine.okr.domain.gateway.OkrTaskCreateCmd;
import org.flowengine.okr.domain.gateway.OkrTaskGateway;
import org.flowengine.okr.domain.repository.FeOkrCycleRepository;
import org.flowengine.okr.domain.repository.FeOkrKeyResultRepository;
import org.flowengine.okr.domain.repository.FeOkrObjectiveRepository;
import org.flowengine.okr.domain.repository.FeOkrPlanRepository;
import org.flowengine.okr.domain.repository.FeOkrTaskLinkRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 计划层测试（五级结构「周期 → 目标 → KR → 计划 → 任务」的第四层）。
 *
 * <p>开发时间：2026-11-10 作者：chenweihua
 *
 * <p>只测这次真正新增的东西，四组各有明确命题：
 * <ol>
 *   <li>{@code deriveStatus} 四个分支——计划状态不落库、纯由任务派生，
 *       写错一次整棵树的色块都在骗人；</li>
 *   <li>{@code createWithPlans} 两个失败分支 + 成功分支，以及 {@code create} 的同一口径——
 *       产品规则「至少一项计划与一项任务」的原子入口，断言到「计划写了几条、
 *       拆解按几批回挂」这个粒度，才算证明规则真的落盘；</li>
 *   <li>{@code remove} 被任务占用时拒绝——删计划不留孤儿的护栏；</li>
 *   <li>{@code tree} 的关键字裁剪、祖先链与五层排序——前端只吃这一个接口，
 *       链留错或顺序错，页面直接不可用。</li>
 * </ol>
 *
 * <p>写侧用内存桩（要断言落了几条），只读协作者（目标服务、KR 仓储、网关、人名）用
 * Mockito——它们的行为已被各自的测试类覆盖，本类只关心「被调了几次、返回什么」。
 */
@Tag("dev")
@Tag("local")
@DisplayName("OKR 计划应用服务")
class PlanApplicationServiceTest {

    private static final Long KR_ID = 300L;
    private static final Long KR_ID_2 = 301L;
    private static final Long OBJECTIVE_ID = 200L;
    private static final Long OBJECTIVE_ID_2 = 201L;
    private static final Long CYCLE_ID = 100L;
    private static final Long CYCLE_ID_2 = 101L;
    private static final Long PLAN_A = 11L;
    private static final Long PLAN_B = 12L;
    /** 计划负责人与桩登录人同号：新建 KR 的「仅目标负责人或参与人」闸门才放行 */
    private static final Long OWNER_ID = 100L;

    /**
     * 写路径经 {@code KeyResultApplicationService.create} 时读 {@code LoginHelper} 取登录人，
     * 单测没有 SaToken 会话，取到 null 会被「未获取到登录用户」拦住，
     * 报的就不是各条用例本来的命题。这里固定成目标负责人 100。
     */
    private MockedStatic<LoginHelper> loginHelper;

    @BeforeEach
    void setUp() {
        loginHelper = mockStatic(LoginHelper.class);
        loginHelper.when(LoginHelper::getUserId).thenReturn(OWNER_ID);
    }

    /** 静态桩必须逐条用例关闭，否则会泄漏到同一次构建里的其它测试类 */
    @AfterEach
    void tearDown() {
        loginHelper.close();
    }

    // ==================== 1. deriveStatus 四分支 ====================

    @Test
    @DisplayName("计划状态：无任务 → not_started")
    void deriveStatusEmpty() {
        assertEquals("not_started", PlanApplicationService.deriveStatus(List.of()));
        assertEquals("not_started", PlanApplicationService.deriveStatus(null));
    }

    @Test
    @DisplayName("计划状态：全部完成 → completed（完成得晚的任务不看逾期）")
    void deriveStatusCompleted() {
        assertEquals("completed", PlanApplicationService.deriveStatus(
                List.of(task(1L, true, true), task(2L, true, false))));
    }

    @Test
    @DisplayName("计划状态：有未完成且逾期 → overdue（逾期优先于进行中）")
    void deriveStatusOverdue() {
        assertEquals("overdue", PlanApplicationService.deriveStatus(
                List.of(task(1L, true, false), task(2L, false, true))));
    }

    @Test
    @DisplayName("计划状态：有未完成但未逾期 → in_progress")
    void deriveStatusInProgress() {
        assertEquals("in_progress", PlanApplicationService.deriveStatus(
                List.of(task(1L, true, true), task(2L, false, false))));
    }

    // ==================== 2. createWithPlans / create：原子创建 ====================

    @Test
    @DisplayName("createWithPlans：一条计划都没有 → 拒绝，KR 一行都不写")
    void createWithPlansRejectsEmptyPlans() {
        Harness h = new Harness();

        ServiceException ex = assertThrows(ServiceException.class,
                () -> h.keyResultService.createWithPlans(h.writeKr(), List.of()));

        assertEquals("关键结果至少需要一个计划", ex.getMessage());
        assertEquals(0, h.plans.saved.size());
        assertTrue(h.decomposeCalls.isEmpty());
        // 校验排在 create 之前，所以 KR 表连一次 insert 都不该发生
        verify(h.krRepo, never()).insert(any());
    }

    @Test
    @DisplayName("createWithPlans：计划没带支撑任务 → 拒绝，计划一条不落")
    void createWithPlansRejectsPlanWithoutTasks() {
        Harness h = new Harness();
        OkrPlanCmd noTask = planCmd("推进方案评审");
        noTask.setTasks(List.of());

        ServiceException ex = assertThrows(ServiceException.class,
                () -> h.keyResultService.createWithPlans(h.writeKr(), List.of(noTask)));

        assertEquals("每个计划至少需要一个支撑任务", ex.getMessage());
        assertEquals(0, h.plans.saved.size());
        assertTrue(h.decomposeCalls.isEmpty());
    }

    @Test
    @DisplayName("createWithPlans：成功时逐条写计划、按批回挂任务，归属全部继承 KR")
    void createWithPlansWritesPlansAndTasks() {
        Harness h = new Harness();
        OkrPlanCmd first = planCmd("第一阶段");
        first.setTasks(List.of(taskCmd("任务一"), taskCmd("任务二")));
        OkrPlanCmd second = planCmd("第二阶段");
        second.setSortOrder(1);
        second.setTasks(List.of(taskCmd("任务三")));

        h.keyResultService.createWithPlans(h.writeKr(), List.of(first, second));

        assertEquals(List.of(PLAN_A, PLAN_B), h.plans.saved.stream().map(FeOkrPlan::getId).toList());
        // 计划上的 kr/objective/cycle/owner/dept 全部继承 KR：树按 kr_id 归组，
        // 这几列留空或错填就会让一条计划在任何一棵树上都找不到位置
        for (FeOkrPlan plan : h.plans.saved) {
            assertEquals(KR_ID, plan.getKrId());
            assertEquals(OBJECTIVE_ID, plan.getObjectiveId());
            assertEquals(CYCLE_ID, plan.getCycleId());
            assertEquals(OWNER_ID, plan.getOwnerId());
            assertEquals("0", plan.getDelFlag());
        }
        // 拆解按「一条计划一批任务」回挂：批次数 = 计划数，任务总数 = 各计划 tasks 之和
        assertEquals(List.of(PLAN_A, PLAN_B), h.decomposeCalls.stream().map(Capture::planId).toList());
        assertEquals(3, h.decomposeCalls.stream().mapToInt(c -> c.cmds().size()).sum());
        for (Capture call : h.decomposeCalls) {
            assertEquals(KR_ID, call.krId());
        }
    }

    @Test
    @DisplayName("create：单建计划也必须带任务，缺任务时计划不落库")
    void createRejectsPlanWithoutTasks() {
        Harness h = new Harness();

        ServiceException ex = assertThrows(ServiceException.class,
                () -> h.planService.create(planCmd("只建计划")));

        assertEquals("每个计划至少需要一个支撑任务", ex.getMessage());
        assertEquals(0, h.plans.saved.size());
    }

    @Test
    @DisplayName("create：单建计划走同一条链路，归属取自 KR、任务按新计划回挂")
    void createSavesPlanAndDecomposesTasks() {
        Harness h = new Harness();
        OkrPlanCmd cmd = planCmd("推进方案评审");
        cmd.setTasks(List.of(taskCmd("评审材料")));

        Long id = h.planService.create(cmd);

        assertEquals(PLAN_A, id);
        assertEquals(1, h.plans.saved.size());
        FeOkrPlan saved = h.plans.saved.get(0);
        assertEquals("推进方案评审", saved.getTitle());
        assertEquals(KR_ID, saved.getKrId());
        // 请求没给负责人 → 继承 KR 的负责人：计划总得有个可问责的人
        assertEquals(OWNER_ID, saved.getOwnerId());
        assertEquals(1, h.decomposeCalls.size());
        assertEquals(KR_ID, h.decomposeCalls.get(0).krId());
        assertEquals(PLAN_A, h.decomposeCalls.get(0).planId());
        assertEquals(1, h.decomposeCalls.get(0).cmds().size());
    }

    // ==================== 3. remove 护栏 ====================

    @Test
    @DisplayName("remove：计划下还挂着支撑任务 → 拒绝，不留无归属孤儿")
    void removeRejectsWhenPlanHasTasks() {
        Harness h = new Harness();
        h.plans.put(plan(PLAN_A, "计划甲", 0));
        h.links.rows.addAll(List.of(link(1L, PLAN_A, KR_ID), link(2L, PLAN_A, KR_ID),
                link(3L, PLAN_B, KR_ID)));

        ServiceException ex = assertThrows(ServiceException.class, () -> h.planService.remove(PLAN_A));

        assertEquals("该计划下仍有 2 个支撑任务，请先移除任务关联再删除计划", ex.getMessage());
        assertTrue(h.plans.removed.isEmpty());
    }

    @Test
    @DisplayName("remove：计划下没有任务 → 逻辑删除")
    void removeSucceedsWhenFree() {
        Harness h = new Harness();
        h.plans.put(plan(PLAN_A, "计划甲", 0));
        h.links.rows.add(link(1L, PLAN_B, KR_ID));

        h.planService.remove(PLAN_A);

        assertEquals(List.of(PLAN_A), h.plans.removed);
    }

    @Test
    @DisplayName("removeByKr：删 KR 连带清掉它的计划与任务关联，别的 KR 一行不动")
    void removeByKrCascadesPlansAndLinks() {
        Harness h = new Harness();
        h.plans.put(plan(PLAN_A, "计划甲", 0));
        h.plans.put(plan(PLAN_B, "计划乙", 1));
        h.links.rows.addAll(List.of(
                link(1L, PLAN_A, KR_ID),
                link(2L, PLAN_B, KR_ID),
                // 存量数据里「挂了 KR 但没挂计划」的裸关联：同样属于这个 KR，必须一起清掉
                link(3L, null, KR_ID),
                // 另一个 KR 的关联：不能越界删
                link(4L, PLAN_A, 99L)));

        h.planService.removeByKr(KR_ID);

        assertEquals(List.of(PLAN_A, PLAN_B), h.plans.removed);
        assertEquals(List.of(1L, 2L, 3L), h.links.deleted);
    }

    // ==================== 4. tree：裁剪与排序 ====================

    @Test
    @DisplayName("tree：命中任务时保留整条祖先链，同级未命中的计划与 KR 剔除")
    void treeKeywordKeepsAncestorChain() {
        Harness h = newTreeHarness();

        var view = h.planService.tree(null, "  灰度  ");

        // 只有 1 号任务标题含「灰度」→ 其计划、KR、目标、周期都要在；
        // 顺带验证关键字两侧的空白被 trim
        assertEquals(List.of(CYCLE_ID), view.cycles().stream().map(c -> c.cycleId()).toList());
        var objective = view.cycles().get(0).objectives().get(0);
        assertEquals(OBJECTIVE_ID, objective.objectiveId());
        assertEquals(1, objective.krs().size());
        var kr = objective.krs().get(0);
        assertEquals(KR_ID, kr.krId());
        assertEquals(1, kr.plans().size());
        var plan = kr.plans().get(0);
        assertEquals(PLAN_A, plan.planId());
        assertEquals(List.of("任务一 Sprint灰度"), plan.tasks().stream().map(t -> t.title()).toList());
        // 状态按该计划<b>全部</b>任务派生：被裁掉的 T-03 是逾期任务，所以仍是 overdue。
        // 若这里显示 in_progress，说明状态跟着裁剪走了——色块就在骗人
        assertEquals("overdue", plan.status());
    }

    @Test
    @DisplayName("tree：关键字大小写不敏感")
    void treeKeywordIgnoreCase() {
        Harness h = newTreeHarness();

        var view = h.planService.tree(null, "SPRINT");

        assertEquals(1, view.cycles().get(0).objectives().get(0).krs().get(0).plans().get(0).tasks().size());
    }

    @Test
    @DisplayName("tree：命中计划名时保留计划、剔除它不命中的任务")
    void treeKeywordKeepsParentAndPrunesChildren() {
        Harness h = newTreeHarness();

        var view = h.planService.tree(null, "计划乙");

        var kr = view.cycles().get(0).objectives().get(0).krs().get(0);
        assertEquals(KR_ID, kr.krId());
        assertEquals(1, kr.plans().size());
        assertEquals(PLAN_B, kr.plans().get(0).planId());
        // 父保留、子剔除：任务名里都没有「计划乙」
        assertTrue(kr.plans().get(0).tasks().isEmpty());
        // 状态不受裁剪影响：唯一的任务已完成
        assertEquals("completed", kr.plans().get(0).status());
    }

    @Test
    @DisplayName("tree：关键字无命中 → 返回空树而不是满屏噪声")
    void treeKeywordNoHitReturnsEmpty() {
        Harness h = newTreeHarness();

        assertTrue(h.planService.tree(null, "不存在的词").cycles().isEmpty());
    }

    @Test
    @DisplayName("tree：周期按开始时间倒序，目标/KR/计划按 sort_order 再 id，任务按计划起点再编号")
    void treeOrdersAllFiveLevels() {
        Harness h = newTreeHarness();

        var view = h.planService.tree(null, null);

        // 桩刻意先插 Q3 再插 Q4 的兄弟（Q3 起 7 月），排序必须由服务做
        assertEquals(List.of(CYCLE_ID, CYCLE_ID_2), view.cycles().stream().map(c -> c.cycleId()).toList());
        assertEquals("2026 Q4（2026-10-01 ~ 2026-12-31）", view.cycles().get(0).periodLabel());
        // 无目标且不参与关键字裁剪的周期仍作为空节点出现，前端按周期名渲染分组
        assertTrue(view.cycles().get(1).objectives().isEmpty());

        var objectives = view.cycles().get(0).objectives();
        assertEquals(List.of(OBJECTIVE_ID, OBJECTIVE_ID_2),
                objectives.stream().map(o -> o.objectiveId()).toList());
        var krs = objectives.get(0).krs();
        assertEquals(List.of(KR_ID, KR_ID_2), krs.stream().map(k -> k.krId()).toList());
        var plans = krs.get(0).plans();
        assertEquals(List.of(PLAN_A, PLAN_B), plans.stream().map(p -> p.planId()).toList());
        // 任务按 plan_start 升序：T-03（11-01）排在 T-01（11-10）之前，与桩的插入顺序相反
        assertEquals(List.of("T-03", "T-01"),
                plans.get(0).tasks().stream().map(t -> t.taskNo()).toList());
        // 日期一律 yyyy-MM-dd 字符串
        assertEquals("2026-11-01", plans.get(0).startDate());
        assertEquals("2026-11-30", plans.get(0).endDate());
        assertEquals("2026-11-01", plans.get(0).tasks().get(0).startDate());
        assertEquals("2026-11-04", plans.get(0).tasks().get(0).endDate());
        // fe_okr_objective 没有起止列：宁可为 null，也不编一个和周期不一致的日期
        assertNull(objectives.get(0).startDate());
        assertEquals("张三", objectives.get(0).ownerName());
    }

    @Test
    @DisplayName("tree：指定 cycleId 时只出该周期")
    void treeSingleCycle() {
        Harness h = newTreeHarness();

        var view = h.planService.tree(CYCLE_ID, null);

        assertEquals(List.of(CYCLE_ID), view.cycles().stream().map(c -> c.cycleId()).toList());
    }

    @Test
    @DisplayName("tree：指定一个没有目标的周期 → 空树")
    void treeCycleWithoutObjectives() {
        Harness h = newTreeHarness();

        assertTrue(h.planService.tree(CYCLE_ID_2, null).cycles().isEmpty());
    }

    // ==================== 夹具 ====================

    /**
     * 树用例的前置数据：一个周期两个目标（1 个有 KR）、两个 KR、两条计划、三条任务。
     *
     * <p>桩数据的插入顺序刻意与期望的展示顺序相反，这样「排序由服务做」这件事才被测到，
     * 而不是恰好靠桩保持了顺序。
     */
    private Harness newTreeHarness() {
        Harness h = new Harness();
        h.cycles.put(cycle(CYCLE_ID_2, "2026 Q3", LocalDate.parse("2026-07-01"),
                LocalDate.parse("2026-09-30"), "archived"));
        when(h.objectiveService.listByCycle(CYCLE_ID)).thenReturn(List.of(
                objective(OBJECTIVE_ID_2, "降本", 1), objective(OBJECTIVE_ID, "提升营收", 0)));
        // KR 仓储返回的顺序也是反的，验证 sort_order 生效
        when(h.krRepo.selectByObjectiveIds(anyList())).thenReturn(List.of(
                kr(KR_ID_2, OBJECTIVE_ID, "留存提升", 1), kr(KR_ID, OBJECTIVE_ID, "营收翻番", 0)));

        h.plans.put(plan(PLAN_A, "计划甲", 0));
        h.plans.put(plan(PLAN_B, "计划乙", 1));
        h.links.rows.addAll(List.of(
                link(1L, PLAN_A, KR_ID), link(2L, PLAN_B, KR_ID), link(3L, PLAN_A, KR_ID)));

        Map<Long, OkrTaskBriefDTO> briefs = new LinkedHashMap<>();
        briefs.put(1L, brief(1L, "T-01", "任务一 Sprint灰度", "2026-11-10T00:00", false, false));
        briefs.put(2L, brief(2L, "T-02", "任务二", "2026-11-05T00:00", true, false));
        briefs.put(3L, brief(3L, "T-03", "任务三", "2026-11-01T00:00", false, true));
        when(h.gateway.mapTaskBriefs(anyList())).thenReturn(briefs);
        return h;
    }

    /**
     * 一套桩 + 两个真实服务（计划服务、KR 服务）。
     *
     * <p>KR 服务与计划服务接成真实调用链：{@code createWithPlans} 的原子性只有这样才能测出来——
     * 用 mock 的计划服务等于什么都没测。
     */
    private static final class Harness {

        final Plans plans = new Plans();
        final Links links = new Links();
        final Cycles cycles = new Cycles();
        final FeOkrKeyResultRepository krRepo = mock(FeOkrKeyResultRepository.class);
        final ObjectiveApplicationService objectiveService = mock(ObjectiveApplicationService.class);
        final OkrTaskGateway gateway = mock(OkrTaskGateway.class);
        final OkrTestChangeRecorder changeTrace = new OkrTestChangeRecorder();
        /** 拆解调用按顺序记在这里，测试直接读字段断言次数与批次 */
        final List<Capture> decomposeCalls = new ArrayList<>();

        final PlanApplicationService planService;
        final KeyResultApplicationService keyResultService;

        private Harness() {
            cycles.put(cycle(CYCLE_ID, "2026 Q4", LocalDate.parse("2026-10-01"),
                    LocalDate.parse("2026-12-31"), "active"));

            FeOkrObjective objective = objective(OBJECTIVE_ID, "提升营收", 0);
            when(krRepo.selectById(KR_ID)).thenReturn(kr(KR_ID, OBJECTIVE_ID, "营收翻番", 0));
            // insert 回填主键，模拟仓储行为：计划要挂到这个 id 上
            when(krRepo.insert(any())).thenAnswer(inv -> {
                inv.<FeOkrKeyResult>getArgument(0).setId(KR_ID);
                return KR_ID;
            });

            // 六档可见性由 ObjectiveVisibilityTest 负责，本类只声明「目标可读」
            when(objectiveService.readable(any(), any())).thenReturn(true);
            when(objectiveService.listByCycle(any())).thenReturn(List.of());

            FeOkrObjectiveRepository objectiveRepo = mock(FeOkrObjectiveRepository.class);
            when(objectiveRepo.selectById(OBJECTIVE_ID)).thenReturn(objective);

            TaskLinkApplicationService taskLinkSink = mock(TaskLinkApplicationService.class);
            when(taskLinkSink.decompose(anyLong(), any(), anyList())).thenAnswer(inv -> {
                decomposeCalls.add(new Capture(inv.getArgument(0), inv.getArgument(1), inv.getArgument(2)));
                return List.of(1L);
            });

            UserService users = mock(UserService.class);
            when(users.selectUserNicksByIds(anyList())).thenReturn(Map.of(OWNER_ID, "张三"));

            planService = new PlanApplicationService(plans, krRepo, links, cycles, Scopes.noObjectives(),
                    objectiveService, taskLinkSink, gateway, Scopes.permissive(),
                    changeTrace.recorder(), users);
            // 末位复用上面那个「目标可读」桩：KR 读路径与计划层用的是同一份目标可见性判据
            keyResultService = new KeyResultApplicationService(krRepo, objectiveRepo, cycles,
                    Scopes.permissive(), changeTrace.recorder(), planService, objectiveService);
        }

        /** 待新建的 KR：挂 1 号目标、数值型正向指标（基线必填是 M4 的硬要求） */
        FeOkrKeyResult writeKr() {
            return new FeOkrKeyResult()
                    .setObjectiveId(OBJECTIVE_ID)
                    .setTitle("营收翻番")
                    .setOwnerId(OWNER_ID)
                    .setMetricType("numeric")
                    .setDirection("increase")
                    .setStartValue(BigDecimal.ZERO)
                    .setTargetValue(BigDecimal.TEN)
                    .setDelFlag("0");
        }
    }

    /** 一次 decompose 调用的入参快照 */
    private record Capture(Long krId, Long planId, List<OkrTaskCreateCmd> cmds) {
    }

    // ==================== 构造辅助 ====================

    private static OkrPlanCmd planCmd(String title) {
        OkrPlanCmd cmd = new OkrPlanCmd();
        cmd.setKrId(KR_ID);
        cmd.setTitle(title);
        cmd.setStartDate(LocalDate.parse("2026-11-01"));
        cmd.setEndDate(LocalDate.parse("2026-11-30"));
        return cmd;
    }

    private static OkrTaskCreateCmd taskCmd(String title) {
        OkrTaskCreateCmd cmd = new OkrTaskCreateCmd();
        cmd.setTitle(title);
        return cmd;
    }

    private static FeOkrPlan plan(Long id, String title, Integer sortOrder) {
        return new FeOkrPlan()
                .setId(id)
                .setKrId(KR_ID)
                .setObjectiveId(OBJECTIVE_ID)
                .setCycleId(CYCLE_ID)
                .setTitle(title)
                .setOwnerId(OWNER_ID)
                .setSortOrder(sortOrder)
                .setStartDate(LocalDate.parse("2026-11-01"))
                .setEndDate(LocalDate.parse("2026-11-30"))
                .setDelFlag("0");
    }

    private static FeOkrKeyResult kr(Long id, Long objectiveId, String title, Integer sortOrder) {
        return new FeOkrKeyResult()
                .setId(id)
                .setObjectiveId(objectiveId)
                .setCycleId(CYCLE_ID)
                .setTitle(title)
                .setOwnerId(OWNER_ID)
                .setSortOrder(sortOrder)
                .setStatus("active")
                .setDelFlag("0");
    }

    private static FeOkrObjective objective(Long id, String title, Integer sortOrder) {
        return new FeOkrObjective()
                .setId(id)
                .setCycleId(CYCLE_ID)
                .setTitle(title)
                .setOwnerId(OWNER_ID)
                .setSortOrder(sortOrder)
                .setDelFlag("0");
    }

    private static FeOkrCycle cycle(Long id, String name, LocalDate startDate, LocalDate endDate, String status) {
        FeOkrCycle c = new FeOkrCycle();
        c.setId(id);
        c.setCycleName(name);
        c.setStartDate(startDate);
        c.setEndDate(endDate);
        c.setWeekCount(13);
        c.setStatus(status);
        c.setDelFlag("0");
        return c;
    }

    private static FeOkrTaskLink link(Long id, Long planId, Long krId) {
        FeOkrTaskLink l = new FeOkrTaskLink();
        l.setId(id);
        l.setPlanId(planId);
        l.setKeyResultId(krId);
        l.setTaskId(id);
        l.setDelFlag("0");
        return l;
    }

    private static OkrTaskBriefDTO task(Long id, boolean finished, boolean overdue) {
        return brief(id, "T-0" + id, "任务" + id, "2026-11-01T00:00", finished, overdue);
    }

    private static OkrTaskBriefDTO brief(Long id, String taskNo, String title, String planStart,
                                         boolean finished, boolean overdue) {
        OkrTaskBriefDTO b = new OkrTaskBriefDTO();
        b.setTaskId(id);
        b.setTaskNo(taskNo);
        b.setTitle(title);
        b.setOwnerId(OWNER_ID);
        b.setStartDate(LocalDateTime.parse(planStart));
        b.setEndDate(LocalDateTime.parse(planStart).plusDays(3));
        b.setFinished(finished);
        b.setOverdue(overdue);
        return b;
    }

    // ==================== 内存桩（写侧要断言条数，不能 mock） ====================

    /** 会记录写入的计划内存桩：save 自增回填主键，首个 id 即 {@code PLAN_A} */
    private static final class Plans implements FeOkrPlanRepository {
        private final Map<Long, FeOkrPlan> rows = new LinkedHashMap<>();
        private final List<FeOkrPlan> saved = new ArrayList<>();
        private final List<Long> removed = new ArrayList<>();
        private long seq = 10L;

        void put(FeOkrPlan plan) {
            rows.put(plan.getId(), plan);
        }

        @Override
        public Long save(FeOkrPlan plan) {
            plan.setId(++seq);
            rows.put(plan.getId(), plan);
            saved.add(plan);
            return plan.getId();
        }

        @Override
        public int update(FeOkrPlan plan) {
            rows.put(plan.getId(), plan);
            return 1;
        }

        @Override
        public FeOkrPlan findById(Long id) {
            return rows.get(id);
        }

        @Override
        public List<FeOkrPlan> listByKrId(Long krId) {
            return rows.values().stream().filter(p -> p.getKrId().equals(krId)).toList();
        }

        @Override
        public List<FeOkrPlan> listByKrIds(Collection<Long> krIds) {
            return rows.values().stream().filter(p -> krIds.contains(p.getKrId())).toList();
        }

        @Override
        public int removeById(Long id) {
            removed.add(id);
            return rows.remove(id) == null ? 0 : 1;
        }

        @Override
        public int countByKrId(Long krId) {
            return (int) rows.values().stream().filter(p -> p.getKrId().equals(krId)).count();
        }
    }

    /**
     * 任务关联内存桩。
     * 20261110-chenweihua：原来只实现读，因为本类不断言关联写入（那是 decompose 自己的命题）；
     * KR 级联清理（{@code removeByKr}）要断言「逐行解绑」，故补上 deleteById 的记账。
     */
    private static final class Links implements FeOkrTaskLinkRepository {
        private final List<FeOkrTaskLink> rows = new ArrayList<>();
        /** KR 级联清理会逐行解绑，这里记下被删的关联 id 供断言 */
        private final List<Long> deleted = new ArrayList<>();

        @Override
        public FeOkrTaskLink selectById(Long id) {
            return rows.stream().filter(l -> l.getId().equals(id)).findFirst().orElse(null);
        }

        @Override
        public List<FeOkrTaskLink> selectByKeyResultId(Long keyResultId) {
            return rows.stream().filter(l -> l.getKeyResultId().equals(keyResultId)).toList();
        }

        @Override
        public List<FeOkrTaskLink> selectByKeyResultIds(Collection<Long> keyResultIds) {
            return rows.stream().filter(l -> keyResultIds.contains(l.getKeyResultId())).toList();
        }

        @Override
        public List<FeOkrTaskLink> selectByTaskId(Long taskId) {
            return rows.stream().filter(l -> l.getTaskId().equals(taskId)).toList();
        }

        @Override
        public List<FeOkrTaskLink> selectByCycleId(Long cycleId) {
            return List.of();
        }

        @Override
        public FeOkrTaskLink selectByKrAndTask(Long keyResultId, Long taskId) {
            return rows.stream().filter(l -> l.getKeyResultId().equals(keyResultId)
                    && l.getTaskId().equals(taskId)).findFirst().orElse(null);
        }

        @Override
        public Long insert(FeOkrTaskLink link) {
            rows.add(link);
            return link.getId();
        }

        @Override
        public int update(FeOkrTaskLink link) {
            return 0;
        }

        @Override
        public int deleteById(Long id) {
            deleted.add(id);
            return 1;
        }

        @Override
        public int deleteByKrAndTask(Long keyResultId, Long taskId) {
            return 0;
        }
    }

    /** 周期内存桩：树只读 selectAll / selectById */
    private static final class Cycles implements FeOkrCycleRepository {
        private final Map<Long, FeOkrCycle> rows = new LinkedHashMap<>();

        void put(FeOkrCycle cycle) {
            rows.put(cycle.getId(), cycle);
        }

        @Override
        public FeOkrCycle selectById(Long id) {
            return rows.get(id);
        }

        @Override
        public FeOkrCycle selectCurrent() {
            return rows.get(CYCLE_ID);
        }

        @Override
        public org.flowengine.okr.domain.common.PageResult<FeOkrCycle> selectPage(int pageNum, int pageSize,
                                                                                 String status, String keyword) {
            return org.flowengine.okr.domain.common.PageResult.of(List.copyOf(rows.values()),
                    (long) rows.size(), pageNum, pageSize);
        }

        @Override
        public List<FeOkrCycle> selectAll() {
            return List.copyOf(rows.values());
        }

        @Override
        public Long insert(FeOkrCycle cycle) {
            rows.put(cycle.getId(), cycle);
            return cycle.getId();
        }

        @Override
        public int update(FeOkrCycle cycle) {
            return 0;
        }

        @Override
        public int deleteById(Long id) {
            return 0;
        }

        @Override
        public int clearCurrentExcept(Long keepId) {
            return 0;
        }
    }
}
