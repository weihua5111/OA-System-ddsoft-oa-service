package org.flowengine.okr.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.okr.domain.entity.FeOkrBlocker;
import org.flowengine.okr.domain.entity.FeOkrCheckin;
import org.flowengine.okr.domain.entity.FeOkrCycle;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;
import org.flowengine.okr.domain.entity.FeOkrObjective;
import org.flowengine.okr.domain.entity.FeOkrScore;
import org.flowengine.okr.domain.enums.ConfidenceEnum;
import org.flowengine.okr.domain.enums.ObjectiveStatusEnum;
import org.flowengine.okr.domain.repository.FeOkrBlockerRepository;
import org.flowengine.okr.domain.repository.FeOkrCheckinRepository;
import org.flowengine.okr.domain.repository.FeOkrCycleRepository;
import org.flowengine.okr.domain.repository.FeOkrKeyResultRepository;
import org.flowengine.okr.domain.repository.FeOkrObjectiveRepository;
import org.flowengine.okr.domain.repository.FeOkrScoreRepository;
import org.flowengine.okr.domain.service.ScoringEngine;
import org.flowengine.okr.domain.service.StatAggregator;
import org.flowengine.okr.application.support.OkrDataScopeApplier;
import org.flowengine.okr.application.support.OkrDataScopeResolver;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 统计应用服务（方案 §4 M8，8 项：雷达图、团队切换、侧栏、组织下钻、对齐树、
 * 达成分布、质量分析、导出）。S4 验收标准：<b>雷达图数值与库中数据逐项一致</b>。
 *
 * <p>20261010-chenweihua：本类<b>只做取数，不做算法</b>。所有加权、分桶、占比
 * 都委托给 {@link StatAggregator}（纯静态、可穷举单测）。放在这里写的话
 * 「逐项一致」这条验收就只能靠人肉比对。
 *
 * <p><b>本类最重要的三条取数口径</b>（统计看板的 bug 几乎全出在这里）：
 * <ol>
 *   <li><b>已放弃的目标整棵子树排除</b>。放弃的目标是「当初决定不做」，
 *       把它计入达成率会让分母虚高、达成率永远比真实体感低——而使用者只会
 *       觉得「这系统算得不准」，不会想到是分母的问题；</li>
 *   <li><b>组织下钻按 deptId 过滤，且过滤发生在取 KR 之后</b>。
 *       目标与 KR 的 deptId 可能不一致（KR 未填时继承目标），两边都要判；</li>
 *   <li><b>无数据返回 null 而非 0</b>，由 {@link StatAggregator} 保证。</li>
 * </ol>
 *
 * <p>本类<b>不读任务/项目进度</b>（方案 §2 核心红线）。项目信息经只读网关获取，
 * 且仅用于展示「这个 O 关联了哪个项目」，不参与任何分数计算。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StatApplicationService {

    /** 雷达五维度 key。集中在此处，避免前后端各写一遍字符串导致对不上 */
    public static final String DIM_ACHIEVEMENT_RATE = "achievementRate";
    public static final String DIM_PROGRESS_RATE = "progressRate";
    public static final String DIM_HEALTHY_RATE = "healthyRate";
    public static final String DIM_CHECKIN_RATE = "checkinRate";
    public static final String DIM_BLOCKER_FREE_RATE = "blockerFreeRate";

    private static final List<String> DIMENSIONS = List.of(
            DIM_ACHIEVEMENT_RATE, DIM_PROGRESS_RATE, DIM_HEALTHY_RATE,
            DIM_CHECKIN_RATE, DIM_BLOCKER_FREE_RATE);

    /**
     * 跨周期趋势默认周期数（20261110-chenweihua）：与前端趋势图「一屏 8 个点、
     * 标签不重叠」的排版约定对齐，故取 8；调用方（前端周期下拉）可显式覆盖。
     */
    private static final int TREND_DEFAULT_LIMIT = 8;

    /**
     * 跨周期趋势上限（20261110-chenweihua）：本方法按「每周期一次 summary + 一次 radar」
     * 取数（见 {@link #cycleTrend} 注释里的取舍），上限就是查询次数的上限，
     * 24 个点对应「两年季度 ×2 或约半年周度」，再多趋势图自己也读不出来。
     */
    private static final int TREND_MAX_LIMIT = 24;

    private final FeOkrCycleRepository cycleRepository;
    private final FeOkrObjectiveRepository objectiveRepository;
    private final FeOkrKeyResultRepository keyResultRepository;
    private final FeOkrScoreRepository scoreRepository;
    private final FeOkrBlockerRepository blockerRepository;
    private final FeOkrCheckinRepository checkinRepository;
    private final OkrDataScopeResolver dataScopeResolver;

    /**
     * 雷达聚合（方案 §4 M8「雷达图、团队切换、组织下钻」）。
     *
     * @param cycleId 周期 id
     * @param deptId  部门 id，null 表示全量（团队切换靠这个参数实现）
     * @return 五维度取值 + 样本量；无数据的维度值为 null
     */
    public RadarData radar(Long cycleId, Long deptId) {
        requireCycle(cycleId);
        List<FeOkrKeyResult> krs = scopedKeyResults(cycleId, deptId);
        if (krs.isEmpty()) {
            Map<String, BigDecimal> empty = new LinkedHashMap<>();
            DIMENSIONS.forEach(d -> empty.put(d, null));
            return new RadarData(empty, 0, 0);
        }

        List<Long> krIds = krs.stream().map(FeOkrKeyResult::getId).toList();
        Map<Long, FeOkrScore> scoreByKr = scoreByKr(krIds);
        List<BigDecimal> weights = krs.stream().map(FeOkrKeyResult::getWeight).toList();

        // 维度 1 达成率：定稿分优先，未定稿取建议分；未出分的条目整条不参与（而不是算 0）
        List<BigDecimal> achievement = new ArrayList<>();
        List<BigDecimal> achievementWeights = new ArrayList<>();
        for (int i = 0; i < krs.size(); i++) {
            FeOkrScore s = scoreByKr.get(krs.get(i).getId());
            if (s == null) {
                continue;
            }
            BigDecimal value = s.getFinalScore() != null ? s.getFinalScore() : s.getSuggestScore();
            if (value != null) {
                achievement.add(value);
                achievementWeights.add(weights.get(i));
            }
        }

        // 维度 2 进度率：progress 是 0-100 的整数，归一到 0-1 才能和分数同图
        List<BigDecimal> progress = new ArrayList<>();
        List<BigDecimal> progressWeights = new ArrayList<>();
        for (int i = 0; i < krs.size(); i++) {
            Integer p = krs.get(i).getProgress();
            if (p != null) {
                progress.add(BigDecimal.valueOf(Math.min(100, Math.max(0, p)))
                        .divide(BigDecimal.valueOf(100), 4, java.math.RoundingMode.HALF_UP));
                progressWeights.add(weights.get(i));
            }
        }

        // 维度 3 健康率：信心度非 on_track 视为不健康（方案 §4 M4 信心度口径）
        int healthy = 0;
        int confidenceKnown = 0;
        for (FeOkrKeyResult kr : krs) {
            String c = kr.getConfidence();
            if (c == null || c.isBlank()) {
                continue;
            }
            confidenceKnown++;
            if (ConfidenceEnum.ON_TRACK.getCode().equals(c)) {
                healthy++;
            }
        }

        // 维度 4 打卡率：本周已打卡 KR 数 / 总 KR 数（用周期内已打卡去重，不依赖"本周"参数）
        int checkedIn = (int) checkinRepository.selectByKeyResultIds(krIds).stream()
                .map(FeOkrCheckin::getKeyResultId)
                .filter(Objects::nonNull)
                .distinct()
                .count();

        // 维度 5 无阻塞率：1 - 未了结阻塞数 / 总 KR 数
        int openBlockers = blockerRepository.selectByKeyResultIds(krIds).stream()
                .filter(b -> !"resolved".equals(b.getStatus()) && !"closed".equals(b.getStatus()))
                .toList()
                .size();

        Map<String, BigDecimal> dims = new LinkedHashMap<>();
        dims.put(DIM_ACHIEVEMENT_RATE, StatAggregator.weightedAverage(achievement, achievementWeights));
        dims.put(DIM_PROGRESS_RATE, StatAggregator.weightedAverage(progress, progressWeights));
        dims.put(DIM_HEALTHY_RATE, StatAggregator.ratio(healthy, confidenceKnown));
        dims.put(DIM_CHECKIN_RATE, StatAggregator.ratio(checkedIn, krs.size()));
        dims.put(DIM_BLOCKER_FREE_RATE, StatAggregator.ratio(krs.size() - openBlockers, krs.size()));
        return new RadarData(dims, krs.size(), openBlockers);
    }

    /**
     * 达成分布（方案 §4 M8「达成分布」）。
     *
     * @param cycleId 周期 id
     * @param deptId  部门 id，null 为全量
     * @return 三档 + unscored 四键齐全的计数 Map
     */
    public Map<String, Integer> distribution(Long cycleId, Long deptId) {
        requireCycle(cycleId);
        List<FeOkrKeyResult> krs = scopedKeyResults(cycleId, deptId);
        if (krs.isEmpty()) {
            return StatAggregator.distribution(List.of());
        }
        Map<Long, FeOkrScore> scoreByKr = scoreByKr(krs.stream().map(FeOkrKeyResult::getId).toList());
        List<BigDecimal> scores = new ArrayList<>();
        for (FeOkrKeyResult kr : krs) {
            FeOkrScore s = scoreByKr.get(kr.getId());
            if (s == null) {
                scores.add(null);
                continue;
            }
            scores.add(s.getFinalScore() != null ? s.getFinalScore() : s.getSuggestScore());
        }
        return StatAggregator.distribution(scores);
    }

    /**
     * 质量分析（方案 §4 M8「质量分析」）：信心度分布 + 未了结阻塞数。
     *
     * <p>信心度取<b>最新一次打卡</b>而非 KR 上的冗余列：KR 的 confidence 只在打卡时回写，
     * 历史上出现过口径不一致，以打卡记录（事实）为准可以消除这个歧义。
     *
     * @param cycleId 周期 id
     * @param deptId  部门 id，null 为全量
     * @return 质量数据
     */
    public QualityData quality(Long cycleId, Long deptId) {
        requireCycle(cycleId);
        List<FeOkrKeyResult> krs = scopedKeyResults(cycleId, deptId);
        List<Long> krIds = krs.stream().map(FeOkrKeyResult::getId).toList();

        // 每个 KR 取其「最新一次」打卡。
        // 20261110-chenweihua（审计 B9）：判据从 `weekOf(c) > weekOf(exist)` 换成 BY_SUBMIT_ASC ——
        // 只比周次时，同一周内的多条日打卡会被当成等价，先遍历到的那条胜出，
        // 而 selectByKeyResultIds 是升序返回的，于是「最新」实际取成了本周<b>最早</b>那条，
        // 质量看板的信心度分布整体滞后到周一。
        Map<Long, FeOkrCheckin> latestByKr = new HashMap<>();
        for (FeOkrCheckin c : checkinRepository.selectByKeyResultIds(krIds)) {
            if (c.getKeyResultId() == null) {
                continue;
            }
            FeOkrCheckin exist = latestByKr.get(c.getKeyResultId());
            if (exist == null || FeOkrCheckin.BY_SUBMIT_ASC.compare(c, exist) > 0) {
                latestByKr.put(c.getKeyResultId(), c);
            }
        }
        // 未打过卡的 KR 计入 unknown：它们的信心度是「不知道」，不是「正常」
        List<String> confidences = new ArrayList<>();
        for (Long krId : krIds) {
            FeOkrCheckin latest = latestByKr.get(krId);
            confidences.add(latest == null ? null : latest.getConfidence());
        }

        // 阻塞数只统计在可见 KR 上的。⚠️ 不能直接 selectOpenByCycle(cycleId, deptId)：
        // 那个查询没有任何数据权限约束，前端不传 deptId 时会把全公司的遗留阻塞数
        // 混进来，而信心度分布又是按可见 KR 算的——两个数字口径不一致，
        // 看板上会呈现「信心度样本 3 条、未了结阻塞 47 个」这种自相矛盾的组合。
        int openBlockers = krIds.isEmpty() ? 0
                : (int) blockerRepository.selectByKeyResultIds(krIds).stream()
                        .filter(b -> !"resolved".equals(b.getStatus()) && !"closed".equals(b.getStatus()))
                        .count();
        return new QualityData(StatAggregator.confidenceDistribution(confidences),
                openBlockers, krIds.size());
    }

    /**
     * 对齐树（方案 §4 M8「对齐树」）。按 parent_id 组装，父已放弃则整棵子树不可见。
     *
     * <p>20261010-chenweihua：父被放弃时子节点<b>不作为顶层浮现</b>。
     * 让它们浮上来会产生一批「无父的二级节点」，在树视图里看起来像根目标，
     * 使用者会以为公司顶层多了几个战略目标。
     *
     * <p>20261010-chenweihua（M10 接线）：<b>可见性过滤发生在组装树之前</b>，
     * 且被过滤掉的目标不会把子节点「顶」成根节点——否则跨部门的子目标会以
     * 根目标的形式浮上来，看上去像公司多了几个战略目标。
     * 这与「父被放弃则整棵子树不可见」用的是同一套判定，可复用同一段逻辑。
     *
     * @param cycleId 周期 id
     * @return 根节点列表（level=1 或 parent_id=0）
     */
    public List<AlignmentNode> alignmentTree(Long cycleId) {
        requireCycle(cycleId);
        OkrDataScopeApplier scope = dataScopeResolver.applierDefault();
        if (scope.deniesAll()) {
            return List.of();
        }
        List<FeOkrObjective> all = objectiveRepository.selectByCycleId(cycleId);
        List<FeOkrObjective> visible = all.stream()
                .filter(o -> !isAbandoned(o))
                // 公开墙目标对全公司可见，与 ObjectiveApplicationService 同口径
                .filter(o -> "1".equals(o.getIsPublic()) || scope.allowsDept(o.getDeptId()))
                .toList();
        Set<Long> visibleIds = new HashSet<>();
        visible.forEach(o -> visibleIds.add(o.getId()));

        Map<Long, List<FeOkrObjective>> childrenByParent = new HashMap<>();
        List<FeOkrObjective> roots = new ArrayList<>();
        for (FeOkrObjective o : visible) {
            Long parentId = o.getParentId();
            // 父不在可见集合里 = 自己是根，或父被放弃（后者整棵子树不进树）
            boolean parentVisible = parentId != null && parentId != 0L && visibleIds.contains(parentId);
            if (parentVisible) {
                childrenByParent.computeIfAbsent(parentId, k -> new ArrayList<>()).add(o);
            } else if (parentId == null || parentId == 0L) {
                roots.add(o);
            }
            // parentId 指向一个已放弃/已删除的父：直接丢弃，不作为根
        }

        Map<Long, List<FeOkrKeyResult>> krByObjective = new HashMap<>();
        for (FeOkrKeyResult kr : keyResultRepository.selectByObjectiveIds(visibleIds)) {
            krByObjective.computeIfAbsent(kr.getObjectiveId(), k -> new ArrayList<>()).add(kr);
        }

        roots.sort(Comparator.comparing(FeOkrObjective::getId));
        return roots.stream().map(r -> buildNode(r, childrenByParent, krByObjective)).toList();
    }

    /** 递归组装节点（深度受限于目标层级，实际不超过 3-4 层，不需要迭代化） */
    private AlignmentNode buildNode(FeOkrObjective o,
                                    Map<Long, List<FeOkrObjective>> childrenByParent,
                                    Map<Long, List<FeOkrKeyResult>> krByObjective) {
        List<FeOkrKeyResult> krs = krByObjective.getOrDefault(o.getId(), List.of());
        List<BigDecimal> weights = krs.stream().map(FeOkrKeyResult::getWeight).toList();
        List<BigDecimal> progresses = krs.stream()
                .map(k -> k.getProgress() == null ? null
                        : BigDecimal.valueOf(Math.min(100, Math.max(0, k.getProgress())))
                        .divide(BigDecimal.valueOf(100), 4, java.math.RoundingMode.HALF_UP))
                .toList();
        BigDecimal avgProgress = StatAggregator.weightedAverage(progresses, weights);

        List<AlignmentNode> children = childrenByParent.getOrDefault(o.getId(), List.of()).stream()
                .sorted(Comparator.comparing(FeOkrObjective::getId))
                .map(c -> buildNode(c, childrenByParent, krByObjective))
                .toList();
        return new AlignmentNode(o.getId(), o.getTitle(), o.getOwnerId(), o.getDeptId(),
                o.getLevel(), o.getWeight(), o.getProgress(),
                avgProgress, krs.size(), children);
    }

    /**
     * 评分表导出（方案 §4 M8「导出」）。
     *
     * <p>20261010-chenweihua：返回逐 KR 的明细行，<b>不生成文件流</b>。
     * 文件格式（Excel/CSV/前端打印）是前端与运维的选择；后端一旦硬编码一种格式，
     * 改格式就要动后端发版，而这类改动本来只该改前端。
     *
     * <p>三条口径与 {@link #radar} 保持一致（否则「看板上的数」和「导出的数」会不一样，
     * 而使用者一定会去比对，然后不再信任这个系统）：
     * ① 已放弃目标的 KR 不出现；② 未评分行的分数与档位为 {@code null}（不是 0）；
     * ③ 定稿分优先，未定稿取建议分。
     *
     * @param cycleId 周期 id
     * @param deptId  部门 id，null 为全量
     * @return 逐 KR 一行的明细，Map 的键即列名
     */
    public List<Map<String, Object>> exportRows(Long cycleId, Long deptId) {
        requireCycle(cycleId);
        List<FeOkrKeyResult> krs = scopedKeyResults(cycleId, deptId);
        if (krs.isEmpty()) {
            return List.of();
        }
        Map<Long, FeOkrScore> scoreByKr = scoreByKr(krs.stream().map(FeOkrKeyResult::getId).toList());
        Map<Long, FeOkrObjective> objectiveById = new HashMap<>();
        for (FeOkrObjective o : objectiveRepository.selectByCycleId(cycleId)) {
            objectiveById.put(o.getId(), o);
        }

        List<Map<String, Object>> rows = new ArrayList<>(krs.size());
        for (FeOkrKeyResult kr : krs) {
            FeOkrScore s = scoreByKr.get(kr.getId());
            BigDecimal suggest = s == null ? null : s.getSuggestScore();
            BigDecimal finalScore = s == null ? null : s.getFinalScore();
            BigDecimal effective = finalScore != null ? finalScore : suggest;
            FeOkrObjective o = objectiveById.get(kr.getObjectiveId());

            // LinkedHashMap 保列序，导出后列顺序稳定（否则每次打开列序都可能不同）
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("keyResultId", kr.getId());
            row.put("keyResultTitle", kr.getTitle());
            row.put("objectiveId", kr.getObjectiveId());
            row.put("objectiveTitle", o == null ? null : o.getTitle());
            row.put("deptId", kr.getDeptId());
            row.put("ownerId", kr.getOwnerId());
            row.put("weight", kr.getWeight());
            row.put("progress", kr.getProgress());
            row.put("suggestScore", suggest);
            row.put("finalScore", finalScore);
            row.put("effectiveScore", effective);
            row.put("scoreLevel", ScoringEngine.levelOf(effective));
            row.put("locked", s != null && "1".equals(s.getLockedFlag()));
            rows.add(row);
        }
        return rows;
    }

    /**
     * 取周期内可见（未放弃目标之下）的 KR，并按部门收窄。
     *
     * <p>20261010-chenweihua：<b>先按目标状态过滤，再按部门过滤</b>。
     * KR 的 deptId 未填时继承目标，因此两边都要判——只判 KR 会漏掉继承来的部门，
     * 只判目标会漏掉 KR 被单独指定到别的部门的情况。
     *
     * <p>20261010-chenweihua（M10 接线）：<b>本方法是统计看板唯一的取数闸门</b>，
     * radar / distribution / quality / exportRows / alignmentTree 全部经此。
     * 所以数据权限接在这一处，就等于同时护住五个端点——看板会聚合全量数据，
     * 是越权读收益最高的地方，也是最不该依赖「每个端点都记得自己过滤」的地方。
     *
     * <p>两条独立的条件必须同时满足：
     * <ol>
     *   <li>{@code deptId}：调用方（前端团队切换）指定的部门；</li>
     *   <li>登录人的数据范围：即便前端不传 deptId，也不能看到超出可见范围的数据。</li>
     * </ol>
     * 只判其一都会留下越权口子：只判 ①，前端不传 deptId 就是全公司；
     * 只判 ②，前端传一个自己无权看的 deptId 反而把范围放大了。
     */
    private List<FeOkrKeyResult> scopedKeyResults(Long cycleId, Long deptId) {
        OkrDataScopeApplier scope = dataScopeResolver.applierDefault();
        if (scope.deniesAll()) {
            // 拿不到部门 = 明确「统计不出任何数据」。返回空集合而不是继续查，
            // 否则空 IN () 会被 SQL 层忽略，看板会显示全公司数字
            return List.of();
        }
        // 调用方指定了部门：先确认该部门在可见范围内，超出即拒绝（而不是忽略这个参数）
        if (deptId != null && !scope.allowsDept(deptId)) {
            return List.of();
        }
        List<FeOkrObjective> objectives = objectiveRepository.selectByCycleId(cycleId);
        Set<Long> visibleObjectiveIds = new HashSet<>();
        for (FeOkrObjective o : objectives) {
            if (!isAbandoned(o)
                    && matchesDept(o.getDeptId(), deptId)
                    && scope.allowsDept(o.getDeptId())) {
                visibleObjectiveIds.add(o.getId());
            }
        }
        if (visibleObjectiveIds.isEmpty()) {
            return List.of();
        }
        return keyResultRepository.selectByObjectiveIds(visibleObjectiveIds).stream()
                .filter(kr -> matchesDept(kr.getDeptId(), deptId))
                .filter(kr -> scope.allowsDept(kr.getDeptId()))
                .toList();
    }

    /** 部门匹配：deptId 为 null 表示不限 */
    private boolean matchesDept(Long actualDeptId, Long filterDeptId) {
        return filterDeptId == null || filterDeptId.equals(actualDeptId);
    }

    private boolean isAbandoned(FeOkrObjective o) {
        return ObjectiveStatusEnum.ofCode(o.getStatus()) == ObjectiveStatusEnum.ABANDONED;
    }

    private Map<Long, FeOkrScore> scoreByKr(List<Long> krIds) {
        if (krIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, FeOkrScore> map = new HashMap<>();
        for (FeOkrScore s : scoreRepository.selectByKeyResultIds(krIds)) {
            if (s.getKeyResultId() != null) {
                map.put(s.getKeyResultId(), s);
            }
        }
        return map;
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

    /**
     * 看板汇总（20261104-chenweihua 联调补端点）。
     *
     * <p>返回 Dashboard 顶部一眼可见的六个数字：目标总数、KR 总数、三档信心度计数、
     * 平均得分。口径与 {@link #radar} / {@link #distribution} 一致——
     * 复用 {@link #scopedKeyResults} 取 KR，避免同一周期出现两套数字。
     *
     * @param cycleId 周期 id（必填，与其他 stat 端点同口径）
     * @param deptId  部门 id，null 为全量
     */
    public SummaryData summary(Long cycleId, Long deptId) {
        requireCycle(cycleId);
        OkrDataScopeApplier scope = dataScopeResolver.applierDefault();
        if (scope.deniesAll()) {
            return new SummaryData(0, 0, 0, 0, 0, null);
        }
        // 目标数：与 alignmentTree 同口径，排除已放弃 + 按可见范围
        List<FeOkrObjective> objectives = objectiveRepository.selectByCycleId(cycleId).stream()
                .filter(o -> !isAbandoned(o))
                .filter(o -> "1".equals(o.getIsPublic()) || scope.allowsDept(o.getDeptId()))
                .toList();
        List<FeOkrKeyResult> krs = scopedKeyResults(cycleId, deptId);

        int onTrack = 0;
        int atRisk = 0;
        int offTrack = 0;
        BigDecimal scoreSum = BigDecimal.ZERO;
        int scoredCount = 0;
        for (FeOkrKeyResult kr : krs) {
            String c = kr.getConfidence();
            if (ConfidenceEnum.ON_TRACK.getCode().equals(c)) {
                onTrack++;
            } else if ("at_risk".equals(c)) {
                atRisk++;
            } else if ("off_track".equals(c)) {
                offTrack++;
            }
            if (kr.getScore() != null) {
                scoreSum = scoreSum.add(kr.getScore());
                scoredCount++;
            }
        }
        BigDecimal avgScore = scoredCount == 0
                ? null
                : scoreSum.divide(BigDecimal.valueOf(scoredCount), 4, java.math.RoundingMode.HALF_UP);
        return new SummaryData(objectives.size(), krs.size(), onTrack, atRisk, offTrack, avgScore);
    }

    /**
     * 跨周期趋势（20261110-chenweihua，「周期统计图」需求）。
     *
     * <p><b>本方法存在的唯一理由，也是它最重要的一条约束：同一个数字在「统计分析」页
     * 只能有一个值。</b>所以它刻意<b>不写任何聚合逻辑</b>，而是逐周期复用
     * {@link #summary} 与 {@link #radar}——周期内视角与跨周期视角走的是同一份取数代码，
     * 口径不可能分叉。
     *
     * <p><b>被否决的方案：一条 SQL 把所有周期一次 group by 出来。</b>
     * 那样确实省掉循环，但它必须重新表达一遍「分母是谁」：达成率与打卡率的分母是
     * {@link #scopedKeyResults} 给出的「未放弃目标之下、通过数据权限的 KR 集合」，
     * 这条判定同时涉及目标状态、KR 部门继承、DEPT/SELF 档位、公开墙四个条件，
     * 搬进 XML 就是第二份实现。此后任何人调整可见性口径，只会改 Java 那一处，
     * 于是趋势图上的达成率和单周期雷达图上的达成率开始不一致——
     * 而这恰恰是看板最容易被用户抓到、也最致命的一类 bug（用户不会认为是显示问题，
     * 会认为系统算的数不可信）。用 8~24 次已聚合查询换「口径只有一份」，是刻意接受的取舍：
     * 趋势图是低频看板页，不在列表/详情页的热路径上，且每次循环内都是批量查询而非逐 KR 查询。
     *
     * <p><b>周期一条不漏</b>：draft / active / archived 全部状态都进入趋势，
     * 刻意不按状态过滤。按状态过滤会让折线在「上一个季度已归档」处直接断掉，
     * 而归档周期里的数字本来就该留在历史趋势里；没有数据的周期也是一行，
     * 数字为空——趋势图的点数由周期决定，不由权限或数据量决定。
     *
     * <p><b>null 与 0 严格区分</b>（由被复用的两个方法保证，本方法不补任何默认值）：
     * avgScore 为该周期一条评分都没有时返回 null，achievementRate / checkinRate
     * 无数据时返回 null。把它们当 0 画会让趋势线凭空掉到底，用户会去查「这季度谁打了 0 分」。
     *
     * <p><b>deptId 直接透传给被复用的方法</b>，因此部门下钻的语义与其他端点逐字一致：
     * 不传即全公司视角，传了即该部门视角，传一个无权查看的部门得到「行仍在、数字为空」。
     *
     * @param deptId 部门 id，null 为全量（与 summary / radar 同一入口方法处理）
     * @param limit  返回的周期数；null 或非正数取 {@value #TREND_DEFAULT_LIMIT}，上限 {@value #TREND_MAX_LIMIT}
     * @return 按周期开始日期<b>升序</b>的最近 limit 个周期
     */
    public List<CycleTrendRow> cycleTrend(Long deptId, Integer limit) {
        int size = (limit == null || limit <= 0) ? TREND_DEFAULT_LIMIT : Math.min(limit, TREND_MAX_LIMIT);
        // selectAll 是「开始日期倒序」（列表页取最新用），趋势要时间正序，
        // 故这里重排；同一天开始的周期再按 id 升序，保证刷新前后 x 轴顺序稳定
        List<FeOkrCycle> ordered = cycleRepository.selectAll().stream()
                .sorted(Comparator.comparing(FeOkrCycle::getStartDate).thenComparing(FeOkrCycle::getId))
                .toList();
        int from = Math.max(0, ordered.size() - size);

        List<CycleTrendRow> rows = new ArrayList<>(ordered.size() - from);
        for (FeOkrCycle cycle : ordered.subList(from, ordered.size())) {
            SummaryData summaryData = summary(cycle.getId(), deptId);
            RadarData radarData = radar(cycle.getId(), deptId);
            rows.add(new CycleTrendRow(cycle.getId(), cycle.getCycleName(),
                    cycle.getStartDate(), cycle.getEndDate(), cycle.getStatus(),
                    summaryData.objectiveCount(), summaryData.krCount(), summaryData.avgScore(),
                    radarData.dimensions().get(DIM_ACHIEVEMENT_RATE),
                    radarData.dimensions().get(DIM_CHECKIN_RATE),
                    radarData.openBlockerCount()));
        }
        return rows;
    }

    /**
     * 目标逐周进度曲线（20261110-chenweihua，「周期统计图」需求）。
     *
     * <p><b>progress 复用目标当前进度的加权口径</b>：
     * {@link ObjectiveApplicationService#weightedProgress}，也就是详情页/列表上那个进度条
     * 用的同一个算法，只是把每条 KR 的 currentValue 换成「截至该周最后一次周卡写入的值」。
     * 同一份 KR 列表、同一套权重与缺值折算规则，曲线末点与该目标的当前进度对得上
     * （唯一例外：目标最近一次改动来自日卡——日卡不占周次格子，不会出现在这条周度曲线上，
     * 但它会体现在当前进度里，这与打卡日历的口径一致，不是本方法的新增差异）。
     * 这里绝不能再写一个加权平均：两套实现各自演化后，同一目标会在两处显示两个进度。
     *
     * <p><b>只认周卡，日卡不参与读数推进</b>：日卡的 cycle_week 恒为 0、刻意不占周次格子
     * （见 {@code FeOkrCheckin} 与打卡日历同口径），否则「第 3 周」这一点的读数会被
     * 某天的日卡顶掉，而日历上那一周看起来仍然是空的。
     *
     * <p><b>越界与缺失边界一律沿用现有规则，不发明新判据</b>：
     * 周卡写入侧已拒绝「周次 &gt; 周期总周数」（{@code CheckinApplicationService#submit}），
     * 故读侧只需按周期总周数铺格；权重缺失、三值缺失由被复用的算法按既有口径折算。
     *
     * <p><b>未打卡周与「null 不是 0」</b：某周没有任何周卡，进度按「截至上周的读数」继续
     * （缺卡不等于进度归零）；但该周<b>之前</b>一条周卡都没有时返回 null——
     * 那时进度无从计算，画成 0 会被读成「这季度目标开局归零」。
     *
     * <p><b>未来周次不出点</b>：晚于今天的周还没发生，画出来只能是一条凭空的水平延伸线。
     *
     * @param objectiveId 目标主键
     * @return 该目标所属周期内、按周次升序的逐周进度；目标不可见或无 KR 时为空列表
     */
    public List<WeeklyProgressRow> objectiveWeeklyTrend(Long objectiveId) {
        if (objectiveId == null) {
            throw new ServiceException("目标 id 不能为空");
        }
        FeOkrObjective objective = objectiveRepository.selectById(objectiveId);
        if (objective == null) {
            throw new ServiceException("目标不存在或已删除");
        }
        FeOkrCycle cycle = requireCycle(objective.getCycleId());

        // 取数仍走统计看板唯一的闸门（与 radar / summary 同一入口）：
        // 「放弃子树排除 + 登录人可见范围」在这里一次生效，目标不可见即得到空集合，
        // 曲线为空而不是越权出数
        List<FeOkrKeyResult> krs = scopedKeyResults(objective.getCycleId(), null).stream()
                .filter(kr -> objectiveId.equals(kr.getObjectiveId()))
                .toList();
        if (krs.isEmpty()) {
            return List.of();
        }

        // 一次批量取回全部周卡，按 (KR, 周次) 建索引：逐周铺格时不再查库（避免 N+1）。
        // 同一 KR 同一周只有一张周卡（周卡唯一性由打卡侧保证），故这里不需要「同周取最新」的规则
        Map<Long, Map<Integer, FeOkrCheckin>> cardByKrWeek = new HashMap<>();
        int maxCheckedWeek = 0;
        for (FeOkrCheckin c : checkinRepository.selectByKeyResultIds(
                krs.stream().map(FeOkrKeyResult::getId).toList())) {
            Integer week = c.getCycleWeek();
            if (week == null || week < 1) {
                continue;
            }
            cardByKrWeek.computeIfAbsent(c.getKeyResultId(), k -> new HashMap<>()).put(week, c);
            maxCheckedWeek = Math.max(maxCheckedWeek, week);
        }

        int totalWeeks = cycle.getWeekCount() == null ? 0 : cycle.getWeekCount();
        if (totalWeeks <= 0) {
            // 周期未设总周数：与打卡日历同口径，退化为「按已有周卡的最大周次铺格」，
            // 否则一条曲线都画不出来
            totalWeeks = maxCheckedWeek;
        }

        LocalDate today = LocalDate.now();
        List<WeeklyProgressRow> rows = new ArrayList<>();
        boolean anyCardSoFar = false;
        // 先把读数清成「一条周卡都还没有」的基线：库里带回的 currentValue 是最后一次打卡的
        // 最新值，若不清零直接进循环，第 1 周会拿着最后一周的读数，曲线开头凭空高出一截、
        // 之后逐周往下走——这正是「历史曲线倒挂」这类投诉的来源。
        // 里程碑 KR 的 currentValue 本来就是 null，清与不清同值，不影响其恒计 0 的既有口径。
        for (FeOkrKeyResult kr : krs) {
            kr.setCurrentValue(null);
        }
        for (int week = 1; week <= totalWeeks; week++) {
            // 周起点按周期开始日期 + (周次-1)×7 推算，与 week_count 的推算口径（同一公式）一致
            LocalDate weekStart = cycle.getStartDate().plusDays(7L * (week - 1));
            if (weekStart.isAfter(today)) {
                break;
            }
            int weekCheckinCount = 0;
            for (FeOkrKeyResult kr : krs) {
                FeOkrCheckin card = cardByKrWeek.getOrDefault(kr.getId(), Map.of()).get(week);
                if (card == null) {
                    continue;
                }
                // 只在本请求私有的实体副本上推进读数，绝不回写库：落库的 currentValue
                // 是「最新值」，把历史曲线的中间值写回去会污染当前进度
                kr.setCurrentValue(card.getCurrentValue());
                anyCardSoFar = true;
                weekCheckinCount++;
            }
            rows.add(new WeeklyProgressRow(week, weekStart,
                    anyCardSoFar ? ObjectiveApplicationService.weightedProgress(krs) : null,
                    weekCheckinCount));
        }
        return rows;
    }

    /**
     * 看板汇总数据（20261104-chenweihua）。
     *
     * @param objectiveCount 可见目标数（已排除放弃目标）
     * @param krCount        可见 KR 数
     * @param onTrackCount   信心度 on_track 的 KR 数
     * @param atRiskCount    信心度 at_risk 的 KR 数
     * @param offTrackCount  信心度 off_track 的 KR 数
     * @param avgScore       KR 平均得分（0-1），无评分 KR 时为 null
     */
    public record SummaryData(int objectiveCount, int krCount,
                              int onTrackCount, int atRiskCount, int offTrackCount,
                              BigDecimal avgScore) {
    }

    /**
     * 雷达数据。
     *
     * @param dimensions   五维度取值，无数据的维度为 null
     * @param keyResultCount 参与统计的 KR 数（样本量，供前端标注"基于 N 条"）
     * @param openBlockerCount 未了结阻塞数
     */
    public record RadarData(Map<String, BigDecimal> dimensions,
                            int keyResultCount,
                            int openBlockerCount) {
    }

    /**
     * 质量数据。
     *
     * @param confidenceDistribution 信心度分布（四键齐全）
     * @param openBlockerCount       未了结阻塞数
     * @param keyResultCount         参与统计的 KR 数
     */
    public record QualityData(Map<String, Integer> confidenceDistribution,
                              int openBlockerCount,
                              int keyResultCount) {
    }

    /**
     * 对齐树节点。
     *
     * @param objectiveId   目标 id
     * @param title         标题
     * @param ownerId       负责人
     * @param deptId        所属部门
     * @param level         层级
     * @param weight        权重
     * @param progress      目标自身进度（DB 冗余列）
     * @param avgProgress   由其下 KR 加权算出的进度（与 progress 可能不同，
     *                      progress 是落库快照，avgProgress 是实时口径，两者都给出供对比）
     * @param keyResultCount 下挂 KR 数
     * @param children      子节点
     */
    public record AlignmentNode(Long objectiveId, String title, Long ownerId, Long deptId,
                                Integer level, BigDecimal weight, Integer progress,
                                BigDecimal avgProgress, int keyResultCount,
                                List<AlignmentNode> children) {
    }

    /**
     * 跨周期趋势的单行（20261110-chenweihua，{@link #cycleTrend}）。
     *
     * <p>数字全部来自被复用的 {@link #summary} / {@link #radar}，本记录不做任何换算或补值：
     * 三个取值（avgScore / achievementRate / checkinRate）都是 0-1 区间，
     * 与该周期单独看时的同名数字<b>逐字相同</b>——这正是本端点的立命之处。
     *
     * @param cycleId          周期 id
     * @param cycleName        周期名称（趋势图 x 轴标签）
     * @param startDate        周期开始日期
     * @param endDate          周期结束日期
     * @param status           周期状态（draft / active / archived）；趋势不按状态过滤，
     *                         原样带回供前端在点上标注「已归档」
     * @param objectiveCount   可见目标数（已排除放弃目标）
     * @param krCount          可见 KR 数（统计分母）
     * @param avgScore         KR 平均得分（0-1）；<b>该周期一条评分都没有时为 null</b>，不是 0
     * @param achievementRate  达成率（0-1）；无数据为 null
     * @param checkinRate      打卡率（0-1）；无数据为 null
     * @param openBlockerCount 未了结阻塞数
     */
    public record CycleTrendRow(Long cycleId, String cycleName, LocalDate startDate, LocalDate endDate,
                                String status, int objectiveCount, int krCount, BigDecimal avgScore,
                                BigDecimal achievementRate, BigDecimal checkinRate, int openBlockerCount) {
    }

    /**
     * 目标逐周进度曲线的单行（20261110-chenweihua，{@link #objectiveWeeklyTrend}）。
     *
     * @param cycleWeek    周期第 N 周（从 1 起，与周卡的 cycle_week 同一编号体系）
     * @param weekStart    该周起始日（周期开始日 + (N-1)×7 天，与 week_count 推算同口径）
     * @param progress     0-100 的目标加权进度；<b>该周之前一条周卡都没有时为 null</b>
     *                     （「无从计算」，前端应断点处理而不是画成 0）
     * @param checkinCount 该周的周卡条数（缺卡周为 0；缺卡周的 progress 沿用上周读数，
     *                     两者分开表达「有没有人报」和「报到哪儿了」两件事）
     */
    public record WeeklyProgressRow(int cycleWeek, LocalDate weekStart, Integer progress, int checkinCount) {
    }
}
