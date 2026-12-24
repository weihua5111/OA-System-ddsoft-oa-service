package org.flowengine.okr.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.okr.application.cmd.OkrPlanCmd;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrCheckin;
import org.flowengine.okr.domain.entity.FeOkrCycle;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;
import org.flowengine.okr.domain.entity.FeOkrObjective;
import org.flowengine.okr.domain.enums.ConfidenceEnum;
import org.flowengine.okr.domain.enums.KrDirectionEnum;
import org.flowengine.okr.domain.enums.KrMetricTypeEnum;
import org.flowengine.okr.domain.enums.KrTypeEnum;
import org.flowengine.okr.domain.enums.OkrDataScopeEnum;
import org.flowengine.okr.domain.repository.FeOkrCycleRepository;
import org.flowengine.okr.domain.repository.FeOkrKeyResultRepository;
import org.flowengine.okr.domain.repository.FeOkrObjectiveRepository;
import org.flowengine.okr.application.support.OkrChangeRecorder;
import org.flowengine.okr.application.support.OkrPages;
import org.flowengine.okr.application.support.OkrDataScopeApplier;
import org.flowengine.okr.application.support.OkrDataScopeResolver;
import org.flowengine.okr.application.support.OkrKeyResultVisibility;
import org.flowengine.okr.application.support.OkrPeopleJson;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 关键结果应用服务（方案 §4 M3，9 项：4 种指标类型、Committed/Aspirational、
 * 先进+滞后指标、方向、进度推算）。
 *
 * <p>：<b>本类是「任务完成 ≠ KR 达成」红线的守卫点</b>。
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
     * <p>：基线（startValue）必填是方案 §4 M4 的硬要求——
     * 不填基线则 (current-0)/(target-0) 会给出一个看似合理的百分比，
     * 任何进步都被算成达成，评分彻底失去区分度。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long create(FeOkrKeyResult kr) {
        if (kr == null) {
            throw new ServiceException("关键结果信息不能为空");
        }
        kr.requireIdentity();
        if (kr.getObjectiveId() == null) {
            throw new ServiceException("关键结果必须挂在一个目标下");
        }
        FeOkrObjective objective = objectiveRepository.selectById(kr.getObjectiveId());
        if (objective == null) {
            throw new ServiceException("目标不存在或已删除");
        }
        // 只有目标负责人或目标参与人可以新建 KR。
        // 前端按同一口径隐藏入口，但前端隐藏不是权限——直接调接口也必须被这道闸门拦住。
        assertCanCreateKr(objective);
        return persistNewKeyResult(kr, objective);
    }

    /**
     * 新建 KR 的落库段（权限校验之后）：周期可写守卫 → 继承归属 → 指标三值校验 → 补缺省值 → 落库 → 留痕。
     * 抽出来供 {@link #create(FeOkrKeyResult)} 与能力入口 {@link #createFromCapability} 共用，
     * 两条路径的领域规则完全一致，只有权限判定口径不同（界面用登录态 + 参与人，能力用显式 userId + 作者）。
     */
    private Long persistNewKeyResult(FeOkrKeyResult kr, FeOkrObjective objective) {
        // 归档只读：KR 挂在目标上，目标挂在周期上，写之前必须一路问到周期状态
        assertCycleWritable(requireCycle(objective.getCycleId()));
        // 周期继承自目标，避免 KR 与 O 分属不同周期造成统计口径分裂
        kr.inheritFrom(objective);
        kr.validateMetricAndValues();
        kr.initForCreate();
        Long id = keyResultRepository.insert(kr);
        // M7 自动留痕：新建只有一侧有值，原因没给就记「新建」
        changeRecorder.recordCreate(OkrChangeRecorder.TYPE_KEY_RESULT, id, kr.getCycleId(), kr, null);
        return id;
    }

    /**
     * AI 能力入口（OKR 域 G3）：为目标新增关键结果（等价 okr.kr.create 直写语义）。
     *
     * <p>仅目标负责人/创建人可建（与原直写 OKR_OWNER 口径一致，不依赖登录态）。
     * <p>与原直写的映射与差异（已登记 ADR-002 领域侧差异）：
     * <ul>
     *   <li>metricType 落领域合法码 numeric（原直写 'number' 非法）；krType 落 committed（原 'number' 非法）；</li>
     *   <li>direction 按三值自洽推导：target &lt; start 取 decrease，否则 increase（原固定 'up'，
     *       但原进度公式对 target&lt;start 走逆向分支，推导方向与之等价，且过领域方向自洽校验）；</li>
     *   <li>confidence 固定 on_track（原直写 1；能力入参无 confidence）；</li>
     *   <li>领域要求 start ≠ target（原直写允许相等，领域将拒绝）。</li>
     * </ul>
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createFromCapability(String tenantId, Long userId, Long objectiveId,
                                                    String title, String description, String unit,
                                                    BigDecimal startValue, BigDecimal targetValue,
                                                    BigDecimal currentValue) {
        TenantIsolationGuard.requireTenantForRequest(tenantId, "KeyResultApplicationService.create");
        if (userId == null) {
            throw new ServiceException("未登录或登录已过期");
        }
        if (objectiveId == null) {
            throw new ServiceException("objectiveId 不能为空");
        }
        String normalizedTitle = requireCapabilityText(title, "title", 300, true);
        String normalizedDescription = requireCapabilityText(description, "description", 5000, false);
        String normalizedUnit = requireCapabilityText(unit, "unit", 32, false);

        FeOkrObjective objective = objectiveRepository.selectById(objectiveId);
        if (objective == null || !objective.isAuthor(userId)) {
            throw new ServiceException("目标不存在或仅负责人可添加 KR: id=" + objectiveId);
        }
        BigDecimal start = startValue == null ? BigDecimal.ZERO : startValue;
        BigDecimal target = targetValue == null ? new BigDecimal("100") : targetValue;
        BigDecimal current = currentValue == null ? BigDecimal.ZERO : currentValue;

        FeOkrKeyResult kr = new FeOkrKeyResult();
        kr.setObjectiveId(objectiveId);
        kr.setTitle(normalizedTitle);
        kr.setDescription(normalizedDescription);
        kr.setUnit(normalizedUnit);
        kr.setMetricType(KrMetricTypeEnum.NUMERIC.getCode());
        kr.setKrType(KrTypeEnum.COMMITTED.getCode());
        kr.setDirection(target.compareTo(start) < 0
                ? KrDirectionEnum.DECREASE.getCode() : KrDirectionEnum.INCREASE.getCode());
        kr.setStartValue(start);
        kr.setTargetValue(target);
        kr.setCurrentValue(current);
        kr.setOwnerId(userId);
        kr.setWeight(new BigDecimal("100"));
        kr.setConfidence(ConfidenceEnum.ON_TRACK.getCode());
        kr.setStatus("active");
        kr.setSortOrder(1);
        Long id = persistNewKeyResult(kr, objective);
        // 领域新建不生成 kr_no（界面可后补），能力侧输出契约要求 krNo="KR"+id，与原直写一致
        if (org.flowengine.common.core.utils.StringUtils.isBlank(kr.getKrNo())) {
            kr.setKrNo("KR" + id);
            keyResultRepository.update(kr);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("krId", String.valueOf(id));
        out.put("krNo", kr.getKrNo());
        out.put("created", true);
        return out;
    }

    /**
     * AI 能力入口（OKR 域 G3）：更新关键结果（等价 okr.kr.update 直写语义）。
     *
     * <p>仅目标负责人/创建人可改（原直写 OKR_OWNER 挂在所属目标上）。
     * <p>title/status/confidence 为空表示不改；currentValue 为 null 表示不改。
     * <p>差异（已登记 ADR-002 领域侧差异）：
     * <ul>
     *   <li>currentValue 经 {@link FeOkrKeyResult#applyReading(BigDecimal)} 写入，同时回写
     *       current_value / progress / score 三字段，但不产生打卡记录、无 requireMetricValue 门禁；
     *       原直写只改 current_value 与 progress（不写 score）；</li>
     *   <li>confidence 接收领域枚举码（on_track/at_risk/off_track），原能力为 0-1 数值，
     *       数值→枚举的契约映射由网关/能力层处理（ADR-002 决策 1）；</li>
     *   <li>归档周期拒绝修改（原直写不校验）。</li>
     * </ul>
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateFromCapability(String tenantId, Long userId, Long krId,
                                                    String title, BigDecimal currentValue,
                                                    String status, String confidence) {
        TenantIsolationGuard.requireTenantForRequest(tenantId, "KeyResultApplicationService.update");
        if (userId == null) {
            throw new ServiceException("未登录或登录已过期");
        }
        FeOkrKeyResult exist = requireExists(krId);
        FeOkrObjective objective = exist.getObjectiveId() == null
                ? null : objectiveRepository.selectById(exist.getObjectiveId());
        if (objective == null || !objective.isAuthor(userId)) {
            throw new ServiceException("KR 不存在或仅目标负责人可更新: id=" + krId);
        }
        assertCycleWritable(requireCycle(exist.getCycleId()));
        String normalizedTitle = requireCapabilityText(title, "title", 300, false);
        String normalizedStatus = requireCapabilityText(status, "status", 32, false);
        String normalizedConfidence = requireCapabilityText(confidence, "confidence", 16, false);
        if (normalizedConfidence != null) {
            FeOkrCheckin.validateConfidence(normalizedConfidence);
        }
        Map<String, Object> before = changeRecorder.trace(exist);
        if (normalizedTitle != null) {
            exist.setTitle(normalizedTitle);
        }
        if (normalizedStatus != null) {
            exist.setStatus(normalizedStatus);
        }
        if (normalizedConfidence != null) {
            exist.setConfidence(normalizedConfidence);
        }
        if (currentValue != null) {
            exist.applyReading(currentValue);
        }
        exist.setUpdateBy(userId);
        keyResultRepository.update(exist);
        changeRecorder.recordFieldChanges(OkrChangeRecorder.TYPE_KEY_RESULT, exist.getId(),
                exist.getCycleId(), before, exist, null);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("krId", String.valueOf(krId));
        out.put("progress", currentValue == null ? null : exist.getProgress());
        out.put("currentValue", currentValue);
        out.put("updated", true);
        return out;
    }

    /** 能力入参文本校验：required=true 时非空必填；空白且非必填返回 null 表示「未传不改」。 */
    private static String requireCapabilityText(String raw, String field, int maxLength, boolean required) {
        if (raw == null || raw.isBlank()) {
            if (required) {
                throw new ServiceException(field + " 不能为空");
            }
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.length() > maxLength) {
            throw new ServiceException(field + " 长度不能超过 " + maxLength);
        }
        return trimmed;
    }

    /**
     * KR 带计划原子创建（。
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
     * currentValue 与 progress 不允许经本方法改——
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
        kr.requireIdentity();
        kr.validateMetricAndValues();
        // M7 自动留痕：改动前先取快照，改完逐字段比对（快照必须在覆盖之前取，取晚了一律相等）
        Map<String, Object> before = changeRecorder.trace(exist);
        exist.applyUpdateFrom(kr);
        keyResultRepository.update(exist);
        changeRecorder.recordFieldChanges(OkrChangeRecorder.TYPE_KEY_RESULT, exist.getId(),
                exist.getCycleId(), before, exist, null);
    }

    /**
     * 推算并回填进度（<b>仅供打卡链路调用</b>）。
     *
     * <p>：方法名带 calc 前缀是刻意的，便于在评审时一眼看出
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
        // 当前值/进度/建议分三字段一起写，规则在实体上（与打卡回写共用同一写入口）
        exist.applyReading(currentValue);
        keyResultRepository.update(exist);
    }

    /**
     * 查详情（越权抛异常，方案 §4 M10）。
     *
     * <p>：KR 的部门可能为空（继承目标），因此判定顺序是
     * 「先看 KR 自己的部门，为空则回退到所属目标」——只判 KR 会让大量
     * dept_id 未填的历史 KR 全部被误拒，而只判目标则漏掉 KR 被单独指定到
     * 别的部门的情况。两者都要判，且 KR 优先。
     *
     * <p> C10 延伸）：判据换成四条路径共用的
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
     * <p>：先确认目标本身可读，再取 KR。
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
     * <p>：KR 的可见性由「所属目标」与「KR 自身部门」共同决定。
     * 这里采用<b>取可见目标 → 取这些目标下的 KR → 再按 KR 部门过滤</b>的顺序，
     * 与 StatApplicationService.scopedKeyResults 保持同一口径——
     * 两处口径不一致会让「看板里的 KR 数」与「KR 列表里的条数」对不上，
     * 而使用者一定会去比对。
     *
     * <p> C10 延伸）：可见目标集合改由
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
        return OkrPages.slice(rows, pageNum, pageSize);
    }

    /** 逻辑删除 */
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        FeOkrKeyResult exist = requireExists(id);
        assertCycleWritable(requireCycle(exist.getCycleId()));
        // B3）：先级联清理该 KR 的计划与任务关联，再删 KR。
        // 两张表都按 kr_id 业务键关联、无外键，漏清理不会报错，只会留下一堆
        // 「所属 KR 已消失」的行继续参与打卡候选与统计聚合。
        planApplicationService.removeByKr(id);
        keyResultRepository.deleteById(id);
        changeRecorder.recordDelete(OkrChangeRecorder.TYPE_KEY_RESULT, id, exist.getCycleId(), exist, null);
    }

    /**
     * 新建 KR 的写权限：目标负责人，或目标参与人名单里的人。
     *
     * <p>：抄送人不在放行范围内——抄送只负责通知，不承担写责任。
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
     * 判据挂在周期状态上而不是 KR 自身的 status ——
     * 归档是周期级决定，KR 的 active/closed 是执行态，两者混用会让「这个 KR 为什么不能改」
     * 变成要先看两个字段才能回答的问题。
     */
    private void assertCycleWritable(FeOkrCycle cycle) {
        if (cycle.isArchived()) {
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
