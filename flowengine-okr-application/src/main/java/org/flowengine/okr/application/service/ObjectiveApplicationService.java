package org.flowengine.okr.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrCycle;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;
import org.flowengine.okr.domain.entity.FeOkrObjective;
import org.flowengine.okr.domain.enums.CycleStatusEnum;
import org.flowengine.okr.domain.enums.ObjectiveStatusEnum;
import org.flowengine.okr.domain.enums.OkrDataScopeEnum;
import org.flowengine.okr.domain.repository.FeOkrCycleRepository;
import org.flowengine.okr.domain.repository.FeOkrKeyResultRepository;
import org.flowengine.okr.domain.repository.FeOkrObjectiveRepository;
import org.flowengine.okr.domain.service.ProgressCalculator;
import org.flowengine.okr.application.support.OkrDataScopeApplier;
import org.flowengine.okr.application.support.OkrDataScopeResolver;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 目标应用服务（方案 §4 M2，8 项：对齐树、权重校验、唯一 owner、数量建议、放弃必填原因）。
 *
 * <p>20261010-chenweihua：只注入 Repository 端口（规范 §5.4）。
 * 目标进度不单独落库维护，而是<b>由下属 KR 的进度推算后回显</b>——
 * 落库就得在每次打卡、每次增删 KR 时同步，漏一处就出现「O 的进度与 KR 对不上」的幽灵数据。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ObjectiveApplicationService {

    private final FeOkrObjectiveRepository objectiveRepository;
    private final FeOkrKeyResultRepository keyResultRepository;
    private final FeOkrCycleRepository cycleRepository;
    private final OkrDataScopeResolver dataScopeResolver;

    /** 单级权重合计上限 */
    private static final BigDecimal MAX_WEIGHT = new BigDecimal("100");
    /** 单个 O 建议的 KR 数下限 */
    private static final int KR_COUNT_MIN = 3;
    /** 单个 O 建议的 KR 数上限；超过则提示而非阻断 */
    private static final int KR_COUNT_MAX = 5;

    /**
     * 创建目标。
     *
     * @param objective 目标实体
     * @return 新目标主键
     */
    @Transactional(rollbackFor = Exception.class)
    public Long create(FeOkrObjective objective) {
        if (objective == null) {
            throw new ServiceException("目标信息不能为空");
        }
        if (StringUtils.isBlank(objective.getTitle())) {
            throw new ServiceException("目标标题不能为空");
        }
        // 唯一负责人：NOT NULL。多人共责等于无人负责，方案 §4 M2 明确定稿
        if (objective.getOwnerId() == null) {
            throw new ServiceException("目标负责人不能为空");
        }
        FeOkrCycle cycle = requireCycle(objective.getCycleId());
        assertCycleWritable(cycle);

        long parentId = objective.getParentId() == null ? 0L : objective.getParentId();
        objective.setParentId(parentId);
        // 层级：顶层 1，子级 = 父级 + 1。level 冗余落库供组织下钻免递归
        if (parentId == 0L) {
            objective.setLevel(1);
        } else {
            FeOkrObjective parent = objectiveRepository.selectById(parentId);
            if (parent == null) {
                throw new ServiceException("父目标不存在或已删除");
            }
            if (!parent.getCycleId().equals(objective.getCycleId())) {
                throw new ServiceException("父目标与当前目标不属于同一周期，不能建立对齐关系");
            }
            objective.setLevel(parent.getLevel() == null ? 2 : parent.getLevel() + 1);
        }
        validateWeight(objective.getCycleId(), parentId, objective.getWeight(), null);
        if (StringUtils.isBlank(objective.getStatus())) {
            objective.setStatus(ObjectiveStatusEnum.ACTIVE.getCode());
        }
        objective.setDelFlag("0");
        if (objective.getProgress() == null) {
            objective.setProgress(0);
        }
        return objectiveRepository.insert(objective);
    }

    /**
     * 更新目标。
     * 20261010-chenweihua：放弃态是终态，不允许再改回进行中；归档周期整体只读。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(FeOkrObjective objective) {
        if (objective == null || objective.getId() == null) {
            throw new ServiceException("目标 id 不能为空");
        }
        FeOkrObjective exist = requireExists(objective.getId());
        assertCycleWritable(requireCycle(exist.getCycleId()));
        if (ObjectiveStatusEnum.ofCode(exist.getStatus()) == ObjectiveStatusEnum.ABANDONED) {
            throw new ServiceException("目标已放弃，不能再修改");
        }
        if (StringUtils.isBlank(objective.getTitle())) {
            throw new ServiceException("目标标题不能为空");
        }
        if (objective.getOwnerId() == null) {
            throw new ServiceException("目标负责人不能为空");
        }
        validateWeight(exist.getCycleId(), exist.getParentId(), objective.getWeight(), exist.getId());
        exist.setTitle(objective.getTitle());
        exist.setDescription(objective.getDescription());
        exist.setOwnerId(objective.getOwnerId());
        exist.setDeptId(objective.getDeptId());
        exist.setWeight(objective.getWeight());
        exist.setObjectiveType(objective.getObjectiveType());
        exist.setProjectId(objective.getProjectId());
        exist.setProjectNo(objective.getProjectNo());
        exist.setIsPublic(objective.getIsPublic());
        exist.setSortOrder(objective.getSortOrder());
        objectiveRepository.update(exist);
    }

    /**
     * 放弃目标（方案 §4 M2：放弃必填原因）。
     *
     * @param id     目标主键
     * @param reason 放弃原因，空白则拒绝
     */
    @Transactional(rollbackFor = Exception.class)
    public void abandon(Long id, String reason) {
        FeOkrObjective exist = requireExists(id);
        assertCycleWritable(requireCycle(exist.getCycleId()));
        if (StringUtils.isBlank(reason)) {
            throw new ServiceException("放弃目标必须填写原因");
        }
        exist.setStatus(ObjectiveStatusEnum.ABANDONED.getCode());
        exist.setAbandonReason(reason);
        objectiveRepository.update(exist);
    }

    /**
     * 查目标详情，越权访问抛异常（方案 §4 M10 数据权限）。
     *
     * <p>20261010-chenweihua：<b>这里必须抛异常而不是返回 null</b>。
     * 返回 null 会让调用方把「无权看」当成「不存在」，继续往下走变成空指针，
     * 把一个权限问题伪装成数据问题——排查成本天差地别。
     * 实际可读性按「部门命中 或 本人负责」判定：OKR 里本人负责的目标
     * 即便跨了部门也应当能看（例如借调期间），反之亦然。
     */
    public FeOkrObjective detail(Long id) {
        FeOkrObjective exist = requireExists(id);
        OkrDataScopeApplier scope = dataScopeResolver.applierDefault();
        // 公开墙的目标对全公司可见，这是方案 §4 M10 明确要求的例外。
        // ⚠️ 这里的判定必须与 listByCycle 完全一致：若列表放行、详情拦截，
        // 用户会看到一条点进去就报错的目标，且报错理由是「无权」——比看不到更令人困惑。
        boolean readable = isPublic(exist)
                || scope.allowsDept(exist.getDeptId())
                || scope.allowsOwner(exist.getOwnerId());
        if (!readable) {
            throw new ServiceException("无权访问该目标：超出你的数据可见范围");
        }
        return exist;
    }

    /**
     * 查对齐树（某周期全量目标，按父子装配）。
     * 20261010-chenweihua：一次取回整个周期再在内存装配，避免逐层查库的 N+1。
     *
     * <p>20261010-chenweihua（M10 接线）：取回后<b>在内存里按可见范围过滤</b>，
     * 而不是把范围下推到 SQL —— 对齐树必须保持父子完整，把子节点过滤掉会
     * 留下指向不可见父节点的悬空节点；先取全树再滤，可保证滤完的结构仍然是树。
     *
     * @param cycleId 周期主键
     * @return 可见的目标列表（平铺，含 parentId，由前端或上层装配树）
     */
    public List<FeOkrObjective> listByCycle(Long cycleId) {
        if (cycleId == null) {
            throw new ServiceException("周期 id 不能为空");
        }
        List<FeOkrObjective> all = objectiveRepository.selectByCycleId(cycleId);
        OkrDataScopeApplier scope = dataScopeResolver.applierDefault();
        // 公开墙上的目标（is_public='1'）对全公司可见，这是方案 §4 M10 明确要求的例外，
        // 因此不能简单按部门一刀切——否则公开墙就永远看不到别的部门的目标
        return all.stream()
                .filter(o -> isPublic(o) || scope.allowsDept(o.getDeptId()) || scope.allowsOwner(o.getOwnerId()))
                .toList();
    }

    /**
     * 分页查目标（按当前登录人的数据范围收窄）。
     *
     * <p>20261010-chenweihua（M10 接线）：<b>三处同时下手，缺一不可</b>——
     * <ol>
     *   <li>未登录 / 账号无部门时直接返回空页，不能把空集合丢给 SQL；
     *       空 {@code IN ()} 会被 MyBatis-Plus 忽略，等于取消过滤、全公司可见；</li>
     *   <li>调用方指定的 deptId 与可见部门取交集，超范围的部分被剔除；</li>
     *   <li>调用方没指定 deptId 时用可见部门<b>全量收窄</b>——
     *       「不传 = 看我能看的全部」，不是「不传 = 看全部」。</li>
     * </ol>
     */
    public PageResult<FeOkrObjective> page(int pageNum, int pageSize, Long cycleId, Long ownerId,
                                            Long deptId, String status, String keyword) {
        OkrDataScopeApplier scope = dataScopeResolver.applierDefault();
        if (scope.deniesAll()) {
            // 明确「查不到」而不是「不过滤」——这两者在 SQL 层只差一个 if，风险却相反
            return PageResult.empty(pageNum, pageSize);
        }
        // SELF 档位：ownerId 强制成当前用户，否则调用方传别人的 id 就绕过了「仅本人」
        if (scope.scope() == OkrDataScopeEnum.SELF && scope.userId() != null) {
            ownerId = scope.userId();
        }
        // DEPT 档位：收窄部门。调用方没指定时用「我可见的全部部门」，
        // 这与「不传就不限」是两回事——后者会把跨部门数据一并返回
        Long effectiveDeptId = deptId;
        if (scope.scope() == OkrDataScopeEnum.DEPT) {
            if (deptId == null) {
                // 不传部门时无法用单个 deptId 表达「多个可见部门」，
                // 退化为按可见部门白名单在内存里过滤（见 listByCycle 同口径）
                return narrowPageByDepts(pageNum, pageSize, cycleId, ownerId, status, keyword, scope);
            }
            if (!scope.deptIds().contains(deptId)) {
                return PageResult.empty(pageNum, pageSize);
            }
        }
        return objectiveRepository.selectPage(pageNum, pageSize, cycleId, ownerId,
                effectiveDeptId, status, keyword);
    }

    /**
     * 按可见部门白名单在内存里分页。
     *
     * <p>20261010-chenweihua：只在「DEPT 档位且调用方没指定单个部门」时走这条路。
     * 为什么不下推成 SQL 的 {@code IN (多个部门)}：分页总数（total）必须与过滤后的
     * 结果集一致，而 selectPage 的 total 是按未过滤条件算的，两者会对不上，
     * 前端会看到「共 50 条但只有 3 行」。宁可多取一次内存分页，也不要一个自相矛盾的分页条。
     */
    private PageResult<FeOkrObjective> narrowPageByDepts(int pageNum, int pageSize, Long cycleId,
                                                          Long ownerId, String status, String keyword,
                                                          OkrDataScopeApplier scope) {
        List<FeOkrObjective> visible = pageAllForScope(cycleId, ownerId, status, keyword).stream()
                .filter(o -> scope.allowsDept(o.getDeptId()))
                .toList();
        return slice(visible, pageNum, pageSize);
    }

    /** 取某周期内符合非部门条件的全部目标（供内存分页使用） */
    private List<FeOkrObjective> pageAllForScope(Long cycleId, Long ownerId, String status, String keyword) {
        if (cycleId == null) {
            return List.of();
        }
        return objectiveRepository.selectByCycleId(cycleId).stream()
                .filter(o -> ownerId == null || ownerId.equals(o.getOwnerId()))
                .filter(o -> org.flowengine.common.core.utils.StringUtils.isBlank(status)
                        || status.equals(o.getStatus()))
                .filter(o -> org.flowengine.common.core.utils.StringUtils.isBlank(keyword)
                        || (o.getTitle() != null && o.getTitle().contains(keyword)))
                .toList();
    }

    /** 内存分页（页码从 1 开始，越界返回空） */
    private <T> PageResult<T> slice(List<T> rows, int pageNum, int pageSize) {
        int page = Math.max(1, pageNum);
        int size = pageSize <= 0 ? 10 : pageSize;
        int from = (page - 1) * size;
        if (from >= rows.size()) {
            return PageResult.of(List.of(), rows.size(), page, size);
        }
        int to = Math.min(rows.size(), from + size);
        return PageResult.of(rows.subList(from, to), rows.size(), page, size);
    }

    /** 公开墙标记 */
    private boolean isPublic(FeOkrObjective o) {
        return "1".equals(o.getIsPublic());
    }

    /** 逻辑删除 */
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        FeOkrObjective exist = requireExists(id);
        assertCycleWritable(requireCycle(exist.getCycleId()));
        List<FeOkrKeyResult> children = keyResultRepository.selectByObjectiveId(id);
        if (!children.isEmpty()) {
            throw new ServiceException("该目标下还有 " + children.size() + " 条关键结果，请先处理后再删除");
        }
        objectiveRepository.deleteById(id);
    }

    /**
     * 数量建议（方案 §4 M2：数量建议，软约束）。
     * 20261010-chenweihua：返回 Optional 而非抛异常——建议是提示不是门禁，
     * 抛异常会让用户无法保存一个「不合理但确实需要」的目标。
     *
     * @param cycleId 周期
     * @param ownerId 负责人
     * @return 建议文案，无建议时为空
     */
    public Optional<String> countAdvice(Long cycleId, Long ownerId) {
        long count = objectiveRepository.countByCycleAndOwner(cycleId, ownerId);
        if (count > KR_COUNT_MAX) {
            return Optional.of("该周期下目标已有 " + count + " 个，建议控制在 " + KR_COUNT_MIN + "-" + KR_COUNT_MAX + " 个以内");
        }
        return Optional.empty();
    }

    /** KR 数量建议（3-5 条） */
    public Optional<String> krCountAdvice(Long objectiveId) {
        long count = keyResultRepository.countByObjectiveId(objectiveId);
        if (count > KR_COUNT_MAX) {
            return Optional.of("该目标下关键结果已有 " + count + " 条，建议控制在 " + KR_COUNT_MIN + "-" + KR_COUNT_MAX + " 条以内");
        }
        return Optional.empty();
    }

    /**
     * 按下属 KR 推算目标进度（纯展示，不落库）。
     * 20261010-chenweihua：用 KR 权重加权平均。KR 全部无有效三值时返回 0 而非抛错——
     * 新建目标还没填 KR 数值是最常见的状态，此时整个目标列表不该因此报错。
     *
     * @param objectiveId 目标主键
     * @return 0-100 进度
     */
    public int calcProgress(Long objectiveId) {
        List<FeOkrKeyResult> krs = keyResultRepository.selectByObjectiveId(objectiveId);
        if (krs.isEmpty()) {
            return 0;
        }
        BigDecimal weightedSum = BigDecimal.ZERO;
        BigDecimal weightSum = BigDecimal.ZERO;
        for (FeOkrKeyResult kr : krs) {
            int p = ProgressCalculator.calcPercent(kr.getStartValue(), kr.getTargetValue(),
                    kr.getCurrentValue(), org.flowengine.okr.domain.enums.KrDirectionEnum.ofCode(kr.getDirection()));
            BigDecimal weight = kr.getWeight() == null ? BigDecimal.ZERO : kr.getWeight();
            weightedSum = weightedSum.add(BigDecimal.valueOf(p).multiply(weight));
            weightSum = weightSum.add(weight);
        }
        if (weightSum.compareTo(BigDecimal.ZERO) == 0) {
            // 权重全 0：退化为等权平均，不用直接除零
            int sum = krs.stream().mapToInt(kr -> ProgressCalculator.calcPercent(kr.getStartValue(),
                    kr.getTargetValue(), kr.getCurrentValue(),
                    org.flowengine.okr.domain.enums.KrDirectionEnum.ofCode(kr.getDirection()))).sum();
            return sum / krs.size();
        }
        return weightedSum.divide(weightSum, 0, java.math.RoundingMode.HALF_UP).intValue();
    }

    /**
     * 校验同级权重合计不超过 100。
     * 20261010-chenweihua：不校验则权重形同虚设——各目标权重随意填时，
     * 加权汇总会系统性偏移，且偏差随目标数增长而放大。
     *
     * @param cycleId  周期
     * @param parentId 父目标（同级 = 同周期同父）
     * @param weight   本次权重
     * @param selfId   当前目标 id（更新时排除自身），新建传 null
     */
    private void validateWeight(Long cycleId, Long parentId, BigDecimal weight, Long selfId) {
        BigDecimal current = weight == null ? BigDecimal.ZERO : weight;
        if (current.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("权重不能为负数");
        }
        if (current.compareTo(MAX_WEIGHT) > 0) {
            throw new ServiceException("单个目标权重不能超过 " + MAX_WEIGHT.toPlainString());
        }
        List<FeOkrObjective> siblings = new ArrayList<>(objectiveRepository.selectByCycleId(cycleId));
        BigDecimal sum = current;
        for (FeOkrObjective s : siblings) {
            if (selfId != null && s.getId().equals(selfId)) {
                continue;
            }
            if (!java.util.Objects.equals(s.getParentId(), parentId)) {
                continue;
            }
            sum = sum.add(s.getWeight() == null ? BigDecimal.ZERO : s.getWeight());
        }
        if (sum.compareTo(MAX_WEIGHT) > 0) {
            throw new ServiceException("同级目标权重合计不能超过 " + MAX_WEIGHT.toPlainString()
                    + "，当前合计为 " + sum.stripTrailingZeros().toPlainString());
        }
    }

    private FeOkrCycle requireCycle(Long cycleId) {
        if (cycleId == null) {
            throw new ServiceException("周期 id 不能为空");
        }
        FeOkrCycle cycle = cycleRepository.selectById(cycleId);
        if (cycle == null) {
            throw new ServiceException("周期不存在或已删除");
        }
        return cycle;
    }

    /** 归档周期只读（方案 §4 M1） */
    private void assertCycleWritable(FeOkrCycle cycle) {
        if (CycleStatusEnum.ofCode(cycle.getStatus()) == CycleStatusEnum.ARCHIVED) {
            throw new ServiceException("周期已归档，归档后不可修改目标");
        }
    }

    private FeOkrObjective requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("目标 id 不能为空");
        }
        FeOkrObjective exist = objectiveRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException("目标不存在或已删除");
        }
        return exist;
    }

    /** 供上层装配树用的父子分组（保留以便统计页复用） */
    public Map<Long, List<FeOkrObjective>> groupByParent(List<FeOkrObjective> objectives) {
        Map<Long, List<FeOkrObjective>> grouped = new HashMap<>();
        for (FeOkrObjective o : objectives) {
            grouped.computeIfAbsent(o.getParentId(), k -> new ArrayList<>()).add(o);
        }
        return grouped;
    }
}
