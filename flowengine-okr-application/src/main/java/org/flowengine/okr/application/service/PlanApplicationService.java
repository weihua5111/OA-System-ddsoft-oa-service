package org.flowengine.okr.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.service.UserService;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.okr.application.cmd.OkrPlanCmd;
import org.flowengine.okr.application.support.OkrChangeRecorder;
import org.flowengine.okr.application.support.OkrDataScopeApplier;
import org.flowengine.okr.application.support.OkrDataScopeResolver;
import org.flowengine.okr.application.support.OkrKeyResultVisibility;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * OKR 计划应用服务。
 *
 * <p>开发时间：2026-11-10 作者：chenweihua
 *
 * <p>背景：产品把 OKR 拆成「周期 → 目标 → KR → 计划 → 任务」五级，要求每个 KR 有计划、
 * 每个计划有支撑任务、KR 的打卡要报到计划任务。本服务负责计划层本身，
 * 并给前端一次性出整棵树的聚合读接口（此前要发 4 个请求再自己拼）。
 *
 * <p>三个刻意的设计：
 * <ol>
 *   <li><b>计划状态不落库</b>：由该计划下任务的完成情况派生（{@link #deriveStatus}），
 *       纯函数、可单测，不会出现「任务全完成了、计划还是未开始」。</li>
 *   <li><b>可见性不新造</b>：KR 表没有 visibility 列，计划的可见性就是所属目标的可见性。
 *       目标层直接复用 {@code ObjectiveApplicationService#listByCycle}（六档可见性已经在那里），
 *       单条计划的准入复用 KR 上已有的「目标可见 || KR 本部门 || KR 本人」范式，
 *       不在这个类里再实现一份六档判定——两份口径迟早漂移。</li>
 *   <li><b>树读取按层批量</b>：周期 1 条、目标每周期 1 组、KR / 计划 / 关联各 1 条 IN、
 *       任务详情走网关 1 次、负责人姓名走缓存 1 次。绝不按节点循环查库。</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PlanApplicationService {

    private final FeOkrPlanRepository planRepository;
    private final FeOkrKeyResultRepository keyResultRepository;
    private final FeOkrTaskLinkRepository taskLinkRepository;
    private final FeOkrCycleRepository cycleRepository;
    /** 只为「KR 自身部门为空时回退判所属目标」这一条可见性路径取目标 */
    private final FeOkrObjectiveRepository objectiveRepository;
    private final ObjectiveApplicationService objectiveApplicationService;
    private final TaskLinkApplicationService taskLinkApplicationService;
    private final OkrTaskGateway okrTaskGateway;
    private final OkrDataScopeResolver dataScopeResolver;
    private final OkrChangeRecorder changeRecorder;
    private final UserService userService;

    /** 计划状态：计划下还没有任务 */
    public static final String PLAN_STATUS_NOT_STARTED = "not_started";
    /** 计划状态：有任务但未全部完成、也无逾期 */
    public static final String PLAN_STATUS_IN_PROGRESS = "in_progress";
    /** 计划状态：任务全部完成 */
    public static final String PLAN_STATUS_COMPLETED = "completed";
    /** 计划状态：存在未完成且已逾期的任务 */
    public static final String PLAN_STATUS_OVERDUE = "overdue";

    private static final String NOT_DELETED = "0";

    /** 目标 / KR / 计划统一按 sort_order 再 id 升序，一处定义避免三层各自漂移 */
    private static final Comparator<FeOkrObjective> BY_SORT_THEN_ID_OBJECTIVE =
            bySortThenId(FeOkrObjective::getSortOrder, FeOkrObjective::getId);
    private static final Comparator<FeOkrKeyResult> BY_SORT_THEN_ID_KR =
            bySortThenId(FeOkrKeyResult::getSortOrder, FeOkrKeyResult::getId);
    private static final Comparator<FeOkrPlan> BY_SORT_THEN_ID_PLAN =
            bySortThenId(FeOkrPlan::getSortOrder, FeOkrPlan::getId);
    /** 任务按 plan_start 再 task_no：同一天截止的一批任务，起点才是它们的先后依据 */
    private static final Comparator<OkrTaskBriefDTO> BY_START_THEN_NO_TASK =
            Comparator.comparing(OkrTaskBriefDTO::getStartDate, Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparing(OkrTaskBriefDTO::getTaskNo, Comparator.nullsLast(Comparator.naturalOrder()));

    // ==================== 单条计划的增删改查 ====================

    /**
     * 单建计划（{@code POST /okr/plan}）。
     *
     * <p>krId 必须存在且当前用户可读该 KR；ownerId/deptId 缺省取所属 KR。
     * 与随 KR 一起建走同一条 {@link #createPlanWithTasks}：产品规则「新建了计划要有对应的
     * 新建任务，至少一项任务」只在一处表达，两个入口不会写出两套口径。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long create(OkrPlanCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("请求参数不能为空");
        }
        return createPlanWithTasks(requireReadableKeyResult(cmd.getKrId()), cmd);
    }

    /**
     * AI 能力入口（OKR 域 G3）：为目标新增行动计划（等价 okr.plan.create 直写语义）。
     *
     * <p>领域不变式「计划必须挂在 KR 下」「每个计划至少一条支撑任务」由 {@link #createPlanWithTasks}
     * 保持（ADR-002 决策 2：能力扩参数补齐 krId + tasks，不放宽领域门禁）。
     * <p>权限口径与原直写一致：所属目标负责人/创建人，且 KR 必须属于该目标。
     * <p>列宽收敛：title 上限 200、description 上限 1000（fe_okr_plan 列宽），
     * 小于能力 schema 的 300/2000（已登记 ADR-002 领域侧差异）。
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createFromCapability(String tenantId, Long userId, Long objectiveId, Long krId,
                                                    String title, String description,
                                                    LocalDate startDate, LocalDate endDate,
                                                    List<OkrTaskCreateCmd> tasks) {
        TenantIsolationGuard.requireTenantForRequest(tenantId, "PlanApplicationService.create");
        if (userId == null) {
            throw new ServiceException("未登录或登录已过期");
        }
        if (objectiveId == null) {
            throw new ServiceException("objectiveId 不能为空");
        }
        if (krId == null) {
            throw new ServiceException("krId 不能为空，计划必须挂在关键结果下");
        }
        String normalizedDescription = trimOrNull(description);
        if (normalizedDescription != null && normalizedDescription.length() > 1000) {
            throw new ServiceException("description 长度不能超过 1000");
        }
        FeOkrObjective objective = objectiveRepository.selectById(objectiveId);
        if (objective == null || !objective.isAuthor(userId)) {
            throw new ServiceException("目标不存在或仅负责人可添加行动计划: id=" + objectiveId);
        }
        FeOkrKeyResult kr = keyResultRepository.selectById(krId);
        if (kr == null || !objectiveId.equals(kr.getObjectiveId())) {
            throw new ServiceException("关键结果不存在或不属于该目标: id=" + krId);
        }
        OkrPlanCmd cmd = new OkrPlanCmd();
        cmd.setKrId(krId);
        cmd.setTitle(title);
        cmd.setDescription(normalizedDescription);
        cmd.setStartDate(startDate);
        cmd.setEndDate(endDate);
        cmd.setOwnerId(userId);
        cmd.setTasks(tasks);
        Long planId = createPlanWithTasks(kr, cmd);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("planId", String.valueOf(planId));
        out.put("created", true);
        return out;
    }

    /**
     * 建计划 + 建它的支撑任务（{@code /okr/plan} 与 {@code createWithPlans} 两条链路共用）。
     *
     * <p>随 KR 一起建时，KR 的可写性在 {@code assertCanCreateKr} 已判过，调用方直接传入实体、
     * 这里不重复断言可读；单独建计划时由 {@link #create} 先取可读的 KR。
     */
    Long createPlanWithTasks(FeOkrKeyResult kr, OkrPlanCmd cmd) {
        if (cmd == null || cmd.getTasks() == null || cmd.getTasks().isEmpty()) {
            throw new ServiceException("每个计划至少需要一个支撑任务");
        }
        Long planId = savePlan(kr, cmd);
        // 建任务 + 写关联整批交原子的 decompose：它已带标题必填/条数上限/负责人缺省这些既有口径
        taskLinkApplicationService.decompose(kr.getId(), planId, cmd.getTasks());
        return planId;
    }

    /** 校验 + 落库 + 留痕；create 与 createPlanWithTasks 共用，避免两条路校验口径不一致 */
    private Long savePlan(FeOkrKeyResult kr, OkrPlanCmd cmd) {
        String title = FeOkrPlan.requireValidTitle(cmd.getTitle());
        FeOkrPlan.validateDateRange(cmd.getStartDate(), cmd.getEndDate());
        Long ownerId = cmd.getOwnerId() != null ? cmd.getOwnerId() : kr.getOwnerId();

        FeOkrPlan plan = new FeOkrPlan()
                .setTitle(title)
                .setDescription(trimOrNull(cmd.getDescription()))
                .setAttachJson(trimOrNull(cmd.getAttachJson()))
                .setStartDate(cmd.getStartDate())
                .setEndDate(cmd.getEndDate())
                .setOwnerId(ownerId)
                .setDeptId(cmd.getDeptId())
                .setSortOrder(cmd.getSortOrder());
        plan.requireOwner();
        plan.inheritFrom(kr);
        plan.initForCreate();
        Long id = planRepository.save(plan);
        changeRecorder.recordCreate(OkrChangeRecorder.TYPE_PLAN, id, plan.getCycleId(), plan, null);
        return id;
    }

    /** 编辑计划：字段级留痕，实际改了哪个字段记哪条 */
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, OkrPlanCmd cmd) {
        FeOkrPlan exist = requirePlan(id);
        requireReadableKeyResult(exist.getKrId());
        String title = FeOkrPlan.requireValidTitle(cmd.getTitle());
        FeOkrPlan.validateDateRange(cmd.getStartDate(), cmd.getEndDate());

        // before 必须在改动之前取：update 是「查出 exist → 覆盖字段 → 落库」，改完再取前后就一样了
        Map<String, Object> before = changeRecorder.trace(exist);
        exist.setTitle(title)
                .setDescription(trimOrNull(cmd.getDescription()))
                .setStartDate(cmd.getStartDate())
                .setEndDate(cmd.getEndDate());
        // 附件与目标/KR 同口径：空串是清空、null 是不改。
        // 上面 setDescription 是无条件覆盖（说明框清空就是业务语义），
        // 附件不能这么写：编辑弹窗里没碰附件区时前端不回传，覆盖成 null 会静默丢文件。
        if (cmd.getAttachJson() != null) {
            exist.setAttachJson(trimOrNull(cmd.getAttachJson()));
        }
        if (cmd.getOwnerId() != null) {
            exist.setOwnerId(cmd.getOwnerId());
        }
        if (cmd.getDeptId() != null) {
            exist.setDeptId(cmd.getDeptId());
        }
        if (cmd.getSortOrder() != null) {
            exist.setSortOrder(cmd.getSortOrder());
        }
        planRepository.update(exist);
        changeRecorder.recordFieldChanges(OkrChangeRecorder.TYPE_PLAN, exist.getId(),
                exist.getCycleId(), before, exist, null);
    }

    /**
     * 删除计划。计划下还挂着任务时直接拒绝：让计划连关联一起消失，
     * 任务会变成无归属的孤儿，历史打卡也会指向一个空计划。
     */
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        FeOkrPlan exist = requirePlan(id);
        requireReadableKeyResult(exist.getKrId());
        long occupied = taskLinkRepository.selectByKeyResultId(exist.getKrId()).stream()
                .filter(link -> NOT_DELETED.equals(link.getDelFlag()) && id.equals(link.getPlanId()))
                .count();
        if (occupied > 0) {
            throw new ServiceException("该计划下仍有 " + occupied + " 个支撑任务，请先移除任务关联再删除计划");
        }
        planRepository.removeById(id);
        changeRecorder.recordDelete(OkrChangeRecorder.TYPE_PLAN, id, exist.getCycleId(), exist, null);
    }

    /**
     * KR 删除时的级联清理：先摘该 KR 下的全部任务关联，再逻辑删除其全部计划。
     *
     * <p>开发时间：2026-11-10 作者：chenweihua（审计 B3）
     *
     * <p>为什么必须级联：{@code fe_okr_plan.kr_id} 与 {@code fe_okr_task_link.key_result_id}
     * 都没有外键（跨表按业务键关联，见 V20261110_09 的建表说明），旧写法删完 KR 就返回，
     * 留下一堆「所属 KR 已不存在」的计划与关联行。后果不是报错而是算错：
     * 树接口按 kr_id 分组时这些行挂不到任何 KR 上（前端看不见），
     * 但打卡候选、计划派生状态、按 kr_id 的统计 SQL 仍会把它们算进去。
     *
     * <p>为什么不「拒绝删除有计划的 KR」：产品口径是「每个 KR 至少一条计划 + 一条任务」，
     * 真要守卫就等于是所有 KR 都删不掉。删 KR 是低频管理动作，级联清理才是可用的语义；
     * 反过来「删单条计划」仍保留守卫（见 {@link #remove}），因为那是日常操作，
     * 误删计划下的任务会变成无归属孤儿。
     *
     * <p>逐行 delete 而不是加一条 batch SQL：一次 KR 删除通常只有 1~5 条计划、每条 1~3 个任务，
     * 且整段跑在同一事务里；为这种量级往领域端口再加两个方法不划算（性能敏感点是读树，不是删 KR）。
     *
     * <p>协同任务本身不动：任务属 collab 域，跨域写是 v3.1 §2 的红线，这里只解绑关联关系。
     */
    @Transactional(rollbackFor = Exception.class)
    public void removeByKr(Long krId) {
        taskLinkRepository.selectByKeyResultId(krId).stream()
                .filter(link -> NOT_DELETED.equals(link.getDelFlag()))
                .forEach(link -> taskLinkRepository.deleteById(link.getId()));
        planRepository.listByKrId(krId).forEach(plan -> planRepository.removeById(plan.getId()));
    }

    /** 某 KR 下的计划列表（含派生状态与任务明细） */
    @Transactional(readOnly = true)
    public List<OkrPlanNode> listByKr(Long krId) {
        requireReadableKeyResult(krId);
        List<FeOkrPlan> plans = planRepository.listByKrId(krId);
        if (plans.isEmpty()) {
            return List.of();
        }
        Map<Long, List<OkrTaskBriefDTO>> tasksByPlan = groupBriefs(
                taskLinkRepository.selectByKeyResultId(krId));
        Map<Long, String> names = ownerNames(ownerIds(plans, List.of(), List.of(), tasksByPlan.values()));
        List<OkrPlanNode> nodes = new ArrayList<>(plans.size());
        for (FeOkrPlan plan : plans) {
            nodes.add(toPlanNode(plan, tasksByPlan.getOrDefault(plan.getId(), List.of()), names));
        }
        return nodes;
    }

    // ==================== 整棵 OKR 树 ====================

    /**
     * 一次性返回 周期 → 目标 → KR → 计划 → 任务 五级树。
     *
     * @param cycleId 为空则返回全部周期（周期表只有个位数行，不值得为此再分页）
     * @param keyword 大小写不敏感的包含匹配，命中目标名 / KR 名 / 计划名 / 任务名；
     *                命中节点保留整条祖先链，子节点只保留自身命中或子树含命中的那些
     */
    @Transactional(readOnly = true)
    public OkrPlanTreeView tree(Long cycleId, String keyword) {
        String kw = keyword == null ? null : keyword.trim().toLowerCase(Locale.ROOT);
        boolean filtering = kw != null && !kw.isEmpty();

        List<FeOkrCycle> cycles = loadCycles(cycleId);
        if (cycles.isEmpty()) {
            return new OkrPlanTreeView(List.of());
        }

        // 目标层：逐周期取「当前用户可见」的目标，可见性口径完全复用目标服务，不在此重实现
        Map<Long, List<FeOkrObjective>> objectivesByCycle = new HashMap<>();
        List<FeOkrObjective> allObjectives = new ArrayList<>();
        for (FeOkrCycle cycle : cycles) {
            List<FeOkrObjective> visible = objectiveApplicationService.listByCycle(cycle.getId());
            if (!visible.isEmpty()) {
                objectivesByCycle.put(cycle.getId(), visible);
                allObjectives.addAll(visible);
            }
        }
        if (allObjectives.isEmpty()) {
            return new OkrPlanTreeView(List.of());
        }

        List<Long> objectiveIds = allObjectives.stream().map(FeOkrObjective::getId).toList();
        List<FeOkrKeyResult> krs = keyResultRepository.selectByObjectiveIds(objectiveIds);
        List<Long> krIds = krs.stream().map(FeOkrKeyResult::getId).toList();
        List<FeOkrPlan> plans = krIds.isEmpty() ? List.of() : planRepository.listByKrIds(krIds);
        List<FeOkrTaskLink> links = krIds.isEmpty() ? List.of() : taskLinkRepository.selectByKeyResultIds(krIds);

        Map<Long, List<FeOkrKeyResult>> krsByObjective = groupBy(krs, FeOkrKeyResult::getObjectiveId, BY_SORT_THEN_ID_KR);
        Map<Long, List<FeOkrPlan>> plansByKr = groupBy(plans, FeOkrPlan::getKrId, BY_SORT_THEN_ID_PLAN);
        Map<Long, List<OkrTaskBriefDTO>> tasksByPlan = groupBriefs(links);
        Map<Long, String> names = ownerNames(
                ownerIds(plans, allObjectives, krs, tasksByPlan.values()));

        List<CycleNode> cycleNodes = new ArrayList<>(cycles.size());
        for (FeOkrCycle cycle : cycles) {
            List<ObjectiveNode> objectiveNodes = new ArrayList<>();
            for (FeOkrObjective objective : sorted(objectivesByCycle.get(cycle.getId()),
                    BY_SORT_THEN_ID_OBJECTIVE)) {
                ObjectiveNode node = buildObjective(objective, krsByObjective, plansByKr, tasksByPlan,
                        names, kw, filtering);
                if (node != null) {
                    objectiveNodes.add(node);
                }
            }
            // 关键字检索下没有任何目标命中的周期整条不出现
            if (filtering && objectiveNodes.isEmpty()) {
                continue;
            }
            cycleNodes.add(new CycleNode(cycle.getId(), cycle.getCycleName(), periodLabel(cycle), objectiveNodes));
        }
        return new OkrPlanTreeView(cycleNodes);
    }

    /** 周期按开始时间倒序（最新在前）；指定 cycleId 时只有 0 或 1 行，排序无成本 */
    private List<FeOkrCycle> loadCycles(Long cycleId) {
        List<FeOkrCycle> cycles = new ArrayList<>();
        if (cycleId == null) {
            cycles.addAll(cycleRepository.selectAll());
        } else {
            FeOkrCycle cycle = cycleRepository.selectById(cycleId);
            if (cycle != null) {
                cycles.add(cycle);
            }
        }
        cycles.sort(Comparator.comparing(FeOkrCycle::getStartDate,
                Comparator.nullsLast(Comparator.reverseOrder())));
        return cycles;
    }

    private ObjectiveNode buildObjective(FeOkrObjective objective,
                                         Map<Long, List<FeOkrKeyResult>> krsByObjective,
                                         Map<Long, List<FeOkrPlan>> plansByKr,
                                         Map<Long, List<OkrTaskBriefDTO>> tasksByPlan,
                                         Map<Long, String> names, String kw, boolean filtering) {
        boolean selfHit = matches(objective.getTitle(), kw);
        List<KrNode> krNodes = new ArrayList<>();
        for (FeOkrKeyResult kr : krsByObjective.getOrDefault(objective.getId(), List.of())) {
            KrNode node = buildKr(kr, plansByKr, tasksByPlan, names, kw, filtering);
            if (node != null) {
                krNodes.add(node);
            }
        }
        if (filtering && !selfHit && krNodes.isEmpty()) {
            return null;
        }
        // startDate/endDate 传 null：fe_okr_objective 没有起止列，这里造一个日期只会与周期不一致
        return new ObjectiveNode(objective.getId(), objective.getTitle(),
                names.get(objective.getOwnerId()), null, null, krNodes);
    }

    private KrNode buildKr(FeOkrKeyResult kr,
                           Map<Long, List<FeOkrPlan>> plansByKr,
                           Map<Long, List<OkrTaskBriefDTO>> tasksByPlan,
                           Map<Long, String> names, String kw, boolean filtering) {
        boolean selfHit = matches(kr.getTitle(), kw);
        List<PlanNode> planNodes = new ArrayList<>();
        for (FeOkrPlan plan : plansByKr.getOrDefault(kr.getId(), List.of())) {
            PlanNode node = buildPlan(plan, tasksByPlan, names, kw, filtering);
            if (node != null) {
                planNodes.add(node);
            }
        }
        if (filtering && !selfHit && planNodes.isEmpty()) {
            return null;
        }
        return new KrNode(kr.getId(), kr.getTitle(), names.get(kr.getOwnerId()),
                kr.getProgress() == null ? null : BigDecimal.valueOf(kr.getProgress()),
                kr.getStatus(), planNodes);
    }

    private PlanNode buildPlan(FeOkrPlan plan,
                               Map<Long, List<OkrTaskBriefDTO>> tasksByPlan,
                               Map<Long, String> names, String kw, boolean filtering) {
        List<OkrTaskBriefDTO> tasks = tasksByPlan.getOrDefault(plan.getId(), List.of());
        boolean selfHit = matches(plan.getTitle(), kw);
        List<TaskNode> taskNodes = new ArrayList<>(tasks.size());
        for (OkrTaskBriefDTO task : tasks) {
            if (filtering && !matches(task.getTitle(), kw)) {
                continue;
            }
            taskNodes.add(toTaskNode(task, names));
        }
        if (filtering && !selfHit && taskNodes.isEmpty()) {
            return null;
        }
        // 状态按该计划的全部任务派生，不受关键字裁剪影响：裁剪只是展示层的事
        return new PlanNode(plan.getId(), plan.getTitle(), date(plan.getStartDate()), date(plan.getEndDate()),
                deriveStatus(tasks), taskNodes);
    }

    // ==================== 派生状态（纯函数，便于单测） ====================

    /**
     * 计划状态由任务派生，优先级：无任务 → not_started；全部完成 → completed；
     * 存在未完成且逾期 → overdue；其余 → in_progress。
     *
     * <p>逾期排在「进行中」之前，是因为它才是需要被看见的信号：一条计划里只要有一个
     * 拖期的任务，就不该在列表上显示成一切正常。
     */
    public static String deriveStatus(List<OkrTaskBriefDTO> tasks) {
        if (tasks == null || tasks.isEmpty()) {
            return PLAN_STATUS_NOT_STARTED;
        }
        boolean allFinished = true;
        boolean anyOverdue = false;
        for (OkrTaskBriefDTO task : tasks) {
            if (!Boolean.TRUE.equals(task.getFinished())) {
                allFinished = false;
                if (Boolean.TRUE.equals(task.getOverdue())) {
                    anyOverdue = true;
                }
            }
        }
        if (allFinished) {
            return PLAN_STATUS_COMPLETED;
        }
        return anyOverdue ? PLAN_STATUS_OVERDUE : PLAN_STATUS_IN_PROGRESS;
    }

    // ==================== 装配辅助 ====================

    /**
     * task_link 按 planId 归组，任务详情走网关一次批量取。
     * planId 为 NULL 的历史关联不进树（它们只挂 KR，树里没有 KR 级任务的位置）。
     */
    private Map<Long, List<OkrTaskBriefDTO>> groupBriefs(List<FeOkrTaskLink> links) {
        List<Long> taskIds = new ArrayList<>();
        for (FeOkrTaskLink link : links) {
            if (link.getPlanId() != null && NOT_DELETED.equals(link.getDelFlag())) {
                taskIds.add(link.getTaskId());
            }
        }
        Map<Long, List<OkrTaskBriefDTO>> grouped = new HashMap<>();
        if (taskIds.isEmpty()) {
            return grouped;
        }
        Map<Long, OkrTaskBriefDTO> briefs = okrTaskGateway.mapTaskBriefs(taskIds);
        for (FeOkrTaskLink link : links) {
            if (link.getPlanId() == null || !NOT_DELETED.equals(link.getDelFlag())) {
                continue;
            }
            OkrTaskBriefDTO brief = briefs.get(link.getTaskId());
            if (brief != null) {
                grouped.computeIfAbsent(link.getPlanId(), k -> new ArrayList<>()).add(brief);
            }
        }
        grouped.values().forEach(list -> list.sort(BY_START_THEN_NO_TASK));
        return grouped;
    }

    private OkrPlanNode toPlanNode(FeOkrPlan plan, List<OkrTaskBriefDTO> tasks, Map<Long, String> names) {
        List<TaskNode> taskNodes = new ArrayList<>(tasks.size());
        for (OkrTaskBriefDTO task : tasks) {
            taskNodes.add(toTaskNode(task, names));
        }
        return new OkrPlanNode(plan.getId(), plan.getKrId(), plan.getTitle(), plan.getDescription(),
                plan.getAttachJson(), date(plan.getStartDate()), date(plan.getEndDate()), plan.getOwnerId(),
                names.get(plan.getOwnerId()), deriveStatus(tasks), plan.getSortOrder(), taskNodes);
    }

    private TaskNode toTaskNode(OkrTaskBriefDTO task, Map<Long, String> names) {
        return new TaskNode(task.getTaskId(), task.getTaskNo(), task.getTitle(),
                task.getStatus() == null ? null : String.valueOf(task.getStatus()), task.getStatusLabel(),
                date(task.getStartDate() == null ? null : task.getStartDate().toLocalDate()),
                date(task.getEndDate() == null ? null : task.getEndDate().toLocalDate()),
                names.get(task.getOwnerId()),
                Boolean.TRUE.equals(task.getFinished()), Boolean.TRUE.equals(task.getOverdue()));
    }

    /** 归组并组内排序：树的下三层各用一次，避免每层手写一份 */
    private static <T> Map<Long, List<T>> groupBy(List<T> items, Function<T, Long> keyFn, Comparator<T> order) {
        Map<Long, List<T>> map = new HashMap<>();
        if (items == null) {
            return map;
        }
        for (T item : items) {
            map.computeIfAbsent(keyFn.apply(item), k -> new ArrayList<>()).add(item);
        }
        map.values().forEach(list -> list.sort(order));
        return map;
    }

    /** 空集合不复制、不排序，直接返回不可变空表 */
    private static <T> List<T> sorted(List<T> items, Comparator<T> order) {
        if (items == null || items.isEmpty()) {
            return List.of();
        }
        List<T> copy = new ArrayList<>(items);
        copy.sort(order);
        return copy;
    }

    private static <T> Comparator<T> bySortThenId(Function<T, Integer> sortGetter, Function<T, Long> idGetter) {
        return Comparator.comparing(sortGetter, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(idGetter, Comparator.nullsLast(Comparator.naturalOrder()));
    }

    private static Set<Long> ownerIds(List<FeOkrPlan> plans, List<FeOkrObjective> objectives,
                                      List<FeOkrKeyResult> krs, Iterable<List<OkrTaskBriefDTO>> taskGroups) {
        Set<Long> ids = new LinkedHashSet<>();
        for (FeOkrObjective o : objectives) {
            ids.add(o.getOwnerId());
        }
        for (FeOkrKeyResult k : krs) {
            ids.add(k.getOwnerId());
        }
        for (FeOkrPlan p : plans) {
            ids.add(p.getOwnerId());
        }
        for (List<OkrTaskBriefDTO> group : taskGroups) {
            for (OkrTaskBriefDTO t : group) {
                ids.add(t.getOwnerId());
            }
        }
        ids.remove(null);
        return ids;
    }

    /** 负责人姓名一次批量取（走 Redis 缓存）：树里每个节点都要显示人名，逐节点查会变成几十条 SQL */
    private Map<Long, String> ownerNames(Set<Long> ownerIds) {
        if (ownerIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, String> names = userService.selectUserNicksByIds(new ArrayList<>(ownerIds));
        return names == null ? Map.of() : names;
    }

    /**
     * 关键字命中判断。
     * kwLower 为 null 表示没有筛选（tree() 里 keyword 为空串/空白时会传 null），
     * 而各层 build 是无条件调用本方法算 selfHit 的（命中结果只在 filtering=true 时才参与裁剪），
     * 所以这里必须先挡住 null —— 早先少这一层判空，不带关键字打开清单直接 NPE。
     */
    private static boolean matches(String text, String kwLower) {
        return kwLower != null && text != null && text.toLowerCase(Locale.ROOT).contains(kwLower);
    }

    /** 日期一律 yyyy-MM-dd 字符串：直出 LocalDate 要靠序列化器定格式，前端拿到过带偏移量的写法 */
    private static String date(LocalDate value) {
        return value == null ? null : value.toString();
    }

    /**
     * 周期展示标签：{@code fe_okr_cycle} 没有独立的标签列（周期名本身就叫「2026 Q4」这类），
     * 因此按「周期名（起 ~ 止）」拼一个可直接渲染的区间，省得前端每个页面各拼一次、
     * 各拼出一种分隔符。起止缺一时退回纯周期名，不输出「2026 Q4（ ~ ）」这种半截串。
     */
    private static String periodLabel(FeOkrCycle cycle) {
        String label = cycle.getCycleName();
        LocalDate start = cycle.getStartDate();
        LocalDate end = cycle.getEndDate();
        if (start == null || end == null) {
            return label;
        }
        return label + "（" + start + " ~ " + end + "）";
    }

    private static String trimOrNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private FeOkrPlan requirePlan(Long id) {
        FeOkrPlan plan = id == null ? null : planRepository.findById(id);
        if (plan == null) {
            throw new ServiceException("计划不存在或已删除");
        }
        return plan;
    }

    /**
     * KR 存在且当前用户可读。
     *
     * <p>放行条件与树的目标层同源：所属目标在六档可见性内即可读（目标的 KR 自然跟着可见），
     * 否则按 KR 自身部门 / 负责人兜底——KR 的 dept_id 常为空（继承目标），此时回退判目标部门，
     * 这条兜底口径与 {@code KeyResultApplicationService#detail} 字面一致。
     */
    FeOkrKeyResult requireReadableKeyResult(Long krId) {
        if (krId == null) {
            throw new ServiceException("请选择要关联的关键结果");
        }
        FeOkrKeyResult kr = keyResultRepository.selectById(krId);
        if (kr == null || !NOT_DELETED.equals(kr.getDelFlag())) {
            throw new ServiceException("关键结果不存在");
        }
        OkrDataScopeApplier applier = dataScopeResolver.applierDefault();
        FeOkrObjective objective = kr.getObjectiveId() == null
                ? null : objectiveRepository.selectById(kr.getObjectiveId());
        // 判据与打卡 / 任务关联 / KR 四条路径共用一份：目标按六档可读，或 KR 自身部门/负责人兜底
        if (!OkrKeyResultVisibility.readable(kr, objective,
                o -> objectiveApplicationService.readable(o, applier), applier)) {
            throw new ServiceException("无权访问该关键结果");
        }
        return kr;
    }

    // ==================== 对外契约（前端按这些字段名对接，勿改名） ====================

    public record OkrPlanTreeView(List<CycleNode> cycles) {
    }

    public record CycleNode(Long cycleId, String cycleName, String periodLabel, List<ObjectiveNode> objectives) {
    }

    public record ObjectiveNode(Long objectiveId, String name, String ownerName,
                                String startDate, String endDate, List<KrNode> krs) {
    }

    public record KrNode(Long krId, String title, String ownerName, BigDecimal progress,
                         String status, List<PlanNode> plans) {
    }

    public record PlanNode(Long planId, String title, String startDate, String endDate,
                           String status, List<TaskNode> tasks) {
    }

    public record TaskNode(Long taskId, String taskNo, String title, String status, String statusLabel,
                           String startDate, String endDate, String ownerName, boolean finished, boolean overdue) {
    }

    /** 单条计划的读视图：编辑弹窗直接用它回填；status 是派生的，库里没有这一列 */
    public record OkrPlanNode(Long planId, Long krId, String title, String description, String attachJson,
                              String startDate, String endDate, Long ownerId, String ownerName,
                              String status, Integer sortOrder, List<TaskNode> tasks) {
    }
}
