package org.flowengine.okr.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.okr.application.cmd.OkrPlanCmd;
import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrCycle;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;
import org.flowengine.okr.domain.entity.FeOkrObjective;
import org.flowengine.okr.domain.enums.CycleStatusEnum;
import org.flowengine.okr.domain.enums.KrDirectionEnum;
import org.flowengine.okr.domain.enums.KrMetricTypeEnum;
import org.flowengine.okr.domain.enums.KrTypeEnum;
import org.flowengine.okr.domain.enums.OkrDataScopeEnum;
import org.flowengine.okr.domain.repository.FeOkrCycleRepository;
import org.flowengine.okr.domain.repository.FeOkrKeyResultRepository;
import org.flowengine.okr.domain.repository.FeOkrObjectiveRepository;
import org.flowengine.okr.domain.service.ProgressCalculator;
import org.flowengine.okr.domain.service.ScoringEngine;
import org.flowengine.okr.application.support.OkrChangeRecorder;
import org.flowengine.okr.application.support.OkrDataScopeApplier;
import org.flowengine.okr.application.support.OkrDataScopeResolver;
import org.flowengine.okr.application.support.OkrKeyResultVisibility;
import org.flowengine.okr.application.support.OkrPeopleJson;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 关键结果应用服务（方案 §4 M3，9 项：4 种指标类型、Committed/Aspirational、
 * 先进+滞后指标、方向、进度推算）。
 *
 * <p>20261010-chenweihua：<b>本类是「任务完成 ≠ KR 达成」红线的守卫点</b>。
 * progress 只由 {@link #calcAndFillProgress} 按三值推算，且该方法<b>只允许 CheckIn 调用</b>。
 * 任务/项目进度一律经 OkrTaskGateway/OkrProjectGateway 只读展示，绝不写入本服务。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KeyResultApplicationService {

    private final FeOkrKeyResultRepository keyResultRepository;
    private final FeOkrObjectiveRepository objectiveRepository;
    private final FeOkrCycleRepository cycleRepository;
    private final OkrDataScopeResolver dataScopeResolver;
    private final OkrChangeRecorder changeRecorder;
    /**
     * 计划层服务，仅 createWithPlans 用。
     * 开发时间：2026-11-10 作者：chenweihua —— 依赖方向是 KR → 计划；计划服务反过来
     * 不依赖本类（它按 KR 主键自己判可读），所以不会成环。
     */
    private final PlanApplicationService planApplicationService;

    /**
     * 目标应用服务：KR 可见性要先问「所属目标按六档可不可读」。
     * 开发时间：2026-11-10 作者：chenweihua（审计 C10 延伸）—— 刻意加在字段列表末尾，
     * 手写构造点只需追加一个实参；目标服务不反向依赖本类，不会成环。
     */
    private final ObjectiveApplicationService objectiveApplicationService;

    /**
     * 创建 KR。
     *
     * <p>20261010-chenweihua：基线（startValue）必填是方案 §4 M4 的硬要求——
     * 不填基线则 (current-0)/(target-0) 会给出一个看似合理的百分比，
     * 任何进步都被算成达成，评分彻底失去区分度。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long create(FeOkrKeyResult kr) {
        if (kr == null) {
            throw new ServiceException("关键结果信息不能为空");
        }
        if (StringUtils.isBlank(kr.getTitle())) {
            throw new ServiceException("关键结果标题不能为空");
        }
        if (kr.getOwnerId() == null) {
            throw new ServiceException("关键结果负责人不能为空");
        }
        if (kr.getObjectiveId() == null) {
            throw new ServiceException("关键结果必须挂在一个目标下");
        }
        FeOkrObjective objective = objectiveRepository.selectById(kr.getObjectiveId());
        if (objective == null) {
            throw new ServiceException("目标不存在或已删除");
        }
        // 20261107-chenweihua：只有目标负责人或目标参与人可以新建 KR。
        // 前端按同一口径隐藏入口，但前端隐藏不是权限——直接调接口也必须被这道闸门拦住。
        assertCanCreateKr(objective);
        // 归档只读：KR 挂在目标上，目标挂在周期上，写之前必须一路问到周期状态
        assertCycleWritable(requireCycle(objective.getCycleId()));
        // 周期继承自目标，避免 KR 与 O 分属不同周期造成统计口径分裂
        kr.setCycleId(objective.getCycleId());
        kr.setDeptId(kr.getDeptId() == null ? objective.getDeptId() : kr.getDeptId());

        validateMetricAndValues(kr);
        if (StringUtils.isBlank(kr.getKrType())) {
            kr.setKrType(KrTypeEnum.COMMITTED.getCode());
        }
        if (StringUtils.isBlank(kr.getDirection())) {
            kr.setDirection(KrDirectionEnum.INCREASE.getCode());
        }
        if (StringUtils.isBlank(kr.getStatus())) {
            kr.setStatus("active");
        }
        kr.setDelFlag("0");
        // 进度由三值推算，忽略调用方传入值（外部赋值会让红线失守）
        kr.setProgress(computeProgress(kr));
        Long id = keyResultRepository.insert(kr);
        // M7 自动留痕：新建只有一侧有值，原因没给就记「新建」
        changeRecorder.recordCreate(OkrChangeRecorder.TYPE_KEY_RESULT, id, kr.getCycleId(), kr, null);
        return id;
    }

    /**
     * KR 带计划原子创建（20261110-chenweihua）。
     *
     * <p>产品规则：「新建 KR 时必需一起建计划，每条计划至少一条支撑任务，至少一项计划与一项任务」。
     * 之所以在同一事务里做完 建 KR → 建计划 → 建任务 → 写关联，而不是让前端串行发四个请求：
     * 前端发到一半失败就会留下「有 KR 没计划」或「有计划没任务」的半成品，
     * 而这两条恰好是规则要禁止的状态，事后没有任何地方能自动补出来。
     *
     * <p>老的 {@link #create(FeOkrKeyResult)} 一个校验都没加——目标内联建 KR、
     * 复制周期等既有链路都还在按「只建 KR」用，规则只约束新的组合入口。
     *
     * @param kr    待建的关键结果
     * @param plans 计划列表，每条计划自带 tasks（支撑任务）
     * @return 新建 KR 的主键
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createWithPlans(FeOkrKeyResult kr, List<OkrPlanCmd> plans) {
        if (plans == null || plans.isEmpty()) {
            throw new ServiceException("关键结果至少需要一个计划");
        }
        // create 的 kr 已带 objectiveId/cycleId/ownerId（前面各断言已校验并回填），计划层直接继承，不再回查
        Long id = create(kr);
        for (OkrPlanCmd plan : plans) {
            planApplicationService.createPlanWithTasks(kr, plan);
        }
        return id;
    }

    /**
     * 更新 KR。
     * 20261010-chenweihua：currentValue 与 progress 不允许经本方法改——
     * 它们只能由打卡链路（CheckInApplicationService）写入，
     * 否则「进度 = 打卡产出」这条链路会被绕过。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(FeOkrKeyResult kr) {
        if (kr == null || kr.getId() == null) {
            throw new ServiceException("关键结果 id 不能为空");
        }
        FeOkrKeyResult exist = requireExists(kr.getId());
        assertCycleWritable(requireCycle(exist.getCycleId()));
        if (StringUtils.isBlank(kr.getTitle())) {
            throw new ServiceException("关键结果标题不能为空");
        }
        if (kr.getOwnerId() == null) {
            throw new ServiceException("关键结果负责人不能为空");
        }
        validateMetricAndValues(kr);
        // M7 自动留痕：改动前先取快照，改完逐字段比对（快照必须在覆盖之前取，取晚了一律相等）
        Map<String, Object> before = changeRecorder.trace(exist);
        exist.setTitle(kr.getTitle());
        exist.setDescription(kr.getDescription());
        // 附件单独判 null：前端只在附件区变动时回传 attachJson，不传即不改（与目标层同一口径），
        // 免得「改个标题」把别人刚上传的附件清掉。
        if (kr.getAttachJson() != null) {
            exist.setAttachJson(kr.getAttachJson());
        }
        exist.setMetricType(kr.getMetricType());
        exist.setKrType(kr.getKrType());
        exist.setDirection(kr.getDirection());
        exist.setUnit(kr.getUnit());
        exist.setStartValue(kr.getStartValue());
        exist.setTargetValue(kr.getTargetValue());
        exist.setOwnerId(kr.getOwnerId());
        exist.setWeight(kr.getWeight());
        exist.setSortOrder(kr.getSortOrder());
        // 基线/目标变了，进度随之重算（但不改 currentValue，它是打卡的事实记录）
        exist.setProgress(computeProgress(exist));
        keyResultRepository.update(exist);
        changeRecorder.recordFieldChanges(OkrChangeRecorder.TYPE_KEY_RESULT, exist.getId(),
                exist.getCycleId(), before, exist, null);
    }

    /**
     * 推算并回填进度（<b>仅供打卡链路调用</b>）。
     *
     * <p>20261010-chenweihua：方法名带 calc 前缀是刻意的，便于在评审时一眼看出
     * 「谁在改进度」。任务联动提示走的是只读网关，永远调不到这里。
     *
     * @param keyResultId  KR 主键
     * @param currentValue 本次打卡的当前值
     */
    @Transactional(rollbackFor = Exception.class)
    public void calcAndFillProgress(Long keyResultId, BigDecimal currentValue) {
        FeOkrKeyResult exist = requireExists(keyResultId);
        // 归档只读：这是本类最危险的一条写路径 —— 归档后补一次打卡就能把已成定论的
        // 进度与建议分一起改掉，而分数已经上报，改完没有任何痕迹对得上
        assertCycleWritable(requireCycle(exist.getCycleId()));
        exist.setCurrentValue(currentValue);
        exist.setProgress(computeProgress(exist));
        // 同步建议分：分数派生自三值，三值一变分数就过期，留在库里会是错的
        exist.setScore(ScoringEngine.calcScore(exist.getStartValue(), exist.getTargetValue(),
                exist.getCurrentValue(), KrDirectionEnum.ofCode(exist.getDirection())));
        keyResultRepository.update(exist);
    }

    /**
     * 查详情（越权抛异常，方案 §4 M10）。
     *
     * <p>20261010-chenweihua：KR 的部门可能为空（继承目标），因此判定顺序是
     * 「先看 KR 自己的部门，为空则回退到所属目标」——只判 KR 会让大量
     * dept_id 未填的历史 KR 全部被误拒，而只判目标则漏掉 KR 被单独指定到
     * 别的部门的情况。两者都要判，且 KR 优先。
     *
     * <p>20261110-chenweihua（审计 C10 延伸）：判据换成四条路径共用的
     * {@link OkrKeyResultVisibility}，即「所属目标按<b>六档</b>可读 ⇒ 可见」再加上面这条兜底。
     * 旧写法只认部门/负责人，于是需求 8 里「全公司可见」「指定可见成员」两档的目标，
     * 其 KR 在执行清单（计划侧口径）看得见、点进详情却 403。
     */
    public FeOkrKeyResult detail(Long id) {
        FeOkrKeyResult exist = requireExists(id);
        OkrDataScopeApplier scope = dataScopeResolver.applierDefault();
        FeOkrObjective parent = exist.getObjectiveId() == null
                ? null : objectiveRepository.selectById(exist.getObjectiveId());
        if (!OkrKeyResultVisibility.readable(exist, parent,
                o -> objectiveApplicationService.readable(o, scope), scope)) {
            throw new ServiceException("无权访问该关键结果：超出你的数据可见范围");
        }
        return exist;
    }

    /**
     * 查某目标下全部 KR（按数据范围过滤）。
     *
     * <p>20261010-chenweihua：先确认目标本身可读，再取 KR。
     * <b>否则会出现「目标无权看，但它的 KR 列表能拉出来」</b>——
     * 前端只要知道 objectiveId 就能绕过详情接口拿到全部 KR。
     */
    public List<FeOkrKeyResult> listByObjective(Long objectiveId) {
        if (objectiveId == null) {
            throw new ServiceException("目标 id 不能为空");
        }
        OkrDataScopeApplier scope = dataScopeResolver.applierDefault();
        if (scope.deniesAll()) {
            return List.of();
        }
        FeOkrObjective objective = objectiveRepository.selectById(objectiveId);
        if (objective == null) {
            throw new ServiceException("目标不存在或已删除");
        }
        // 目标可见性交给目标服务判六档；此处不再自己复制「公开墙 / 部门 / 负责人」
        if (!objectiveApplicationService.readable(objective, scope)) {
            // 与 detail 同口径：越权读一个已知 id 的目标，报权限问题而不是「目标不存在」
            throw new ServiceException("无权访问该目标下的关键结果：超出你的数据可见范围");
        }
        // 目标已可读 ⇒ 其下 KR 全部可见（与打卡 / 计划侧同一判据）。
        // 旧写法在这里还按 KR 自身部门二次过滤，于是同一条 KR 在目标详情列表里没有、
        // 在执行清单里却有——两处口径不一致才是最难排查的那种「数据时有时无」。
        return keyResultRepository.selectByObjectiveId(objectiveId);
    }

    /**
     * 分页查 KR（按数据范围收窄，方案 §4 M10）。
     *
     * <p>20261010-chenweihua：KR 的可见性由「所属目标」与「KR 自身部门」共同决定。
     * 这里采用<b>取可见目标 → 取这些目标下的 KR → 再按 KR 部门过滤</b>的顺序，
     * 与 StatApplicationService.scopedKeyResults 保持同一口径——
     * 两处口径不一致会让「看板里的 KR 数」与「KR 列表里的条数」对不上，
     * 而使用者一定会去比对。
     *
     * <p>20261110-chenweihua（审计 C10 延伸）：可见目标集合改由
     * {@link ObjectiveApplicationService#readableObjectiveIds} 批量判六档，
     * KR 层过滤与详情走 {@link OkrKeyResultVisibility} 同一份判据；
     * 目标已整份在手，判定不再回表。
     */
    public PageResult<FeOkrKeyResult> page(int pageNum, int pageSize, Long cycleId, Long objectiveId,
                                            Long ownerId, String status, String keyword) {
        OkrDataScopeApplier scope = dataScopeResolver.applierDefault();
        if (scope.deniesAll()) {
            return PageResult.empty(pageNum, pageSize);
        }
        if (scope.scope() == OkrDataScopeEnum.SELF && scope.userId() != null) {
            ownerId = scope.userId();
        }
        if (cycleId == null) {
            // 无法在缺少周期的情况下算出可见目标集合，退化为按部门/负责人直接过滤
            return keyResultRepository.selectPage(pageNum, pageSize, null, objectiveId, ownerId,
                    status, keyword);
        }
        List<FeOkrObjective> cycleObjectives = objectiveRepository.selectByCycleId(cycleId);
        java.util.Set<Long> visibleObjectiveIds =
                objectiveApplicationService.readableObjectiveIds(cycleObjectives, scope);
        if (visibleObjectiveIds.isEmpty()) {
            return PageResult.empty(pageNum, pageSize);
        }
        if (objectiveId != null && !visibleObjectiveIds.contains(objectiveId)) {
            return PageResult.empty(pageNum, pageSize);
        }
        Map<Long, FeOkrObjective> objectiveById = cycleObjectives.stream()
                .collect(java.util.stream.Collectors.toMap(FeOkrObjective::getId, o -> o, (a, b) -> a));
        // SELF 档位下 ownerId 会被重新赋值为当前用户，lambda 里要用最终值，
        // 故先落成 effectively-final 的局部变量（Java 不允许在 lambda 里捕获被改过的形参）
        final Long effectiveOwnerId = ownerId;
        List<Long> targetObjectiveIds = objectiveId != null
                ? List.of(objectiveId)
                : new ArrayList<>(visibleObjectiveIds);
        List<FeOkrKeyResult> rows = OkrKeyResultVisibility
                .filterReadable(keyResultRepository.selectByObjectiveIds(targetObjectiveIds),
                        objectiveById::get, o -> visibleObjectiveIds.contains(o.getId()), scope)
                .stream()
                .filter(kr -> effectiveOwnerId == null || effectiveOwnerId.equals(kr.getOwnerId()))
                .filter(kr -> org.flowengine.common.core.utils.StringUtils.isBlank(status)
                        || status.equals(kr.getStatus()))
                .filter(kr -> org.flowengine.common.core.utils.StringUtils.isBlank(keyword)
                        || (kr.getTitle() != null && kr.getTitle().contains(keyword)))
                .toList();
        return slice(rows, pageNum, pageSize);
    }

    /** 内存分页（页码从 1 开始，越界返回空） */
    private <T> PageResult<T> slice(List<T> rows, int pageNum, int pageSize) {
        int page = Math.max(1, pageNum);
        int size = pageSize <= 0 ? 10 : pageSize;
        int from = (page - 1) * size;
        if (from >= rows.size()) {
            return PageResult.of(List.of(), rows.size(), page, size);
        }
        return PageResult.of(rows.subList(from, Math.min(rows.size(), from + size)),
                rows.size(), page, size);
    }

    /** 逻辑删除 */
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        FeOkrKeyResult exist = requireExists(id);
        assertCycleWritable(requireCycle(exist.getCycleId()));
        // 20261110-chenweihua（审计 B3）：先级联清理该 KR 的计划与任务关联，再删 KR。
        // 两张表都按 kr_id 业务键关联、无外键，漏清理不会报错，只会留下一堆
        // 「所属 KR 已消失」的行继续参与打卡候选与统计聚合。
        planApplicationService.removeByKr(id);
        keyResultRepository.deleteById(id);
        changeRecorder.recordDelete(OkrChangeRecorder.TYPE_KEY_RESULT, id, exist.getCycleId(), exist, null);
    }

    /**
     * 指标类型与三值的联合校验。
     * 20261010-chenweihua：数值型必须有基线+目标且二者不等（否则分母为 0 永不评分），
     * 且方向与数值大小必须自洽（decrease 型不能 target > start，那是方向填反的信号）。
     * 里程碑型跳过数值校验——它本来就没有数值。
     */
    private void validateMetricAndValues(FeOkrKeyResult kr) {
        KrMetricTypeEnum metricType = KrMetricTypeEnum.ofCode(kr.getMetricType());
        if (StringUtils.isNotBlank(kr.getMetricType())) {
            boolean known = false;
            for (KrMetricTypeEnum item : KrMetricTypeEnum.values()) {
                if (item.getCode().equals(kr.getMetricType())) {
                    known = true;
                    break;
                }
            }
            if (!known) {
                throw new ServiceException("非法指标类型：" + kr.getMetricType());
            }
        }
        if (metricType == KrMetricTypeEnum.MILESTONE || metricType == KrMetricTypeEnum.BOOLEAN) {
            return;
        }
        if (kr.getStartValue() == null) {
            throw new ServiceException("关键结果必须填写基线值");
        }
        if (kr.getTargetValue() == null) {
            throw new ServiceException("关键结果必须填写目标值");
        }
        if (kr.getStartValue().compareTo(kr.getTargetValue()) == 0) {
            throw new ServiceException("基线值与目标值不能相同，否则无法计算评分");
        }
        KrDirectionEnum direction = KrDirectionEnum.ofCode(kr.getDirection());
        if (direction == KrDirectionEnum.DECREASE
                && kr.getTargetValue().compareTo(kr.getStartValue()) > 0) {
            // 降本类 KR：目标值应当小于基线。反了说明方向字段与实际数据打架
            throw new ServiceException("逆向指标的目标值应小于基线值，请检查方向或数值");
        }
        if (direction == KrDirectionEnum.INCREASE
                && kr.getTargetValue().compareTo(kr.getStartValue()) < 0) {
            throw new ServiceException("正向指标的目标值应大于基线值，请检查方向或数值");
        }
    }

    /**
     * 新建 KR 的写权限：目标负责人，或目标参与人名单里的人。
     *
     * <p>20261107-chenweihua：抄送人不在放行范围内——抄送只负责通知，不承担写责任。
     * 参与人名单存在目标表的 participant_json 文本列里，解析交给 {@link OkrPeopleJson}，
     * 保证「列表隐藏入口」与「接口闸门」只有一处口径。
     */
    private void assertCanCreateKr(FeOkrObjective objective) {
        Long currentUserId = LoginHelper.getUserId();
        if (currentUserId == null) {
            throw new ServiceException("未获取到登录用户，无法新建关键结果");
        }
        if (currentUserId.equals(objective.getOwnerId())
                || OkrPeopleJson.containsUser(objective.getParticipantJson(), currentUserId)) {
            return;
        }
        throw new ServiceException("仅目标负责人或参与人可以新建关键结果");
    }

    /** 按三值推算进度（内部调用，永不用外部传入的 progress） */
    private int computeProgress(FeOkrKeyResult kr) {
        return ProgressCalculator.calcPercent(kr.getStartValue(), kr.getTargetValue(),
                kr.getCurrentValue(), KrDirectionEnum.ofCode(kr.getDirection()));
    }

    /** 取 KR 所属周期，取不到就是数据不一致，不能默认放行（放行等于归档守卫失效） */
    private FeOkrCycle requireCycle(Long cycleId) {
        if (cycleId == null) {
            throw new ServiceException("关键结果所属周期不能为空");
        }
        FeOkrCycle cycle = cycleRepository.selectById(cycleId);
        if (cycle == null) {
            throw new ServiceException("关键结果所属周期不存在或已删除");
        }
        return cycle;
    }

    /**
     * 归档周期只读（方案 §4 M1）。
     * 20261010-chenweihua：判据挂在周期状态上而不是 KR 自身的 status ——
     * 归档是周期级决定，KR 的 active/closed 是执行态，两者混用会让「这个 KR 为什么不能改」
     * 变成要先看两个字段才能回答的问题。
     */
    private void assertCycleWritable(FeOkrCycle cycle) {
        if (CycleStatusEnum.ofCode(cycle.getStatus()) == CycleStatusEnum.ARCHIVED) {
            throw new ServiceException("周期已归档，归档后不可修改关键结果");
        }
    }

    private FeOkrKeyResult requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("关键结果 id 不能为空");
        }
        FeOkrKeyResult exist = keyResultRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException("关键结果不存在或已删除");
        }
        return exist;
    }
}
