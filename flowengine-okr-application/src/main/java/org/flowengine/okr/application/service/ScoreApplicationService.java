package org.flowengine.okr.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;
import org.flowengine.okr.domain.entity.FeOkrScore;
import org.flowengine.okr.domain.enums.ChangeActionEnum;
import org.flowengine.okr.domain.enums.KrDirectionEnum;
import org.flowengine.okr.domain.repository.FeOkrKeyResultRepository;
import org.flowengine.okr.domain.repository.FeOkrScoreRepository;
import org.flowengine.okr.domain.service.ScoringEngine;
import org.flowengine.okr.application.support.OkrChangeRecorder;
import org.flowengine.okr.application.support.OkrDataScopeApplier;
import org.flowengine.okr.application.support.OkrDataScopeResolver;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 评分应用服务（方案 §4 M6，8 项：引擎算分、三档达成、人工定稿、改分留因、
 * 分数锁定、0 基线保护、权重汇总、评分表导出）。
 *
 * <p>20261010-chenweihua：评分是本系统里唯一会流向<b>考核结果</b>的数据，
 * 因此采用<b>两阶段定稿</b>：
 * <ol>
 *   <li>{@link #computeSuggest} 只写 suggestScore，代表「引擎口径下算出来是多少」；</li>
 *   <li>{@link #finalizeScore} 写 finalScore，代表「人最终认可多少」，改分必须留原因。</li>
 * </ol>
 * 两列分开存，事后才能回答「引擎算对了没、人被改了多少」——只有一个分数列时这个问题永远无解。
 *
 * <p><b>0 基线保护是本服务最重要的守卫</b>：{@code start=target=0} 时若按
 * {@code (current-0)/(0-0)} 计算会得到 NaN 或 Infinity，任何宽松处理都会把它变成满分或 0 分。
 * 两种结果都是错的，因此这里的正确做法是<b>不出分</b>（suggestScore 置空），
 * 由人来判断这种 KR 该如何评定。
 *
 * <p><b>20261106-chenweihua（M6「改分留因」+ M7 自动留痕）</b>：定稿分每次改动都写一条留痕，
 * 原因取业务填写的 adjustReason。此前改分原因只存在评分行自身的 adjust_reason 列上，
 * <b>下一次改分会覆盖上一次</b>——于是「这个 0.6 是怎么变成 0.8 的」在第二次改动之后永久无法回答，
 * 而这恰恰是绩效申诉时唯一需要的问题。留痕表只追加，才撑得住申诉。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ScoreApplicationService {

    private final FeOkrScoreRepository scoreRepository;
    private final FeOkrKeyResultRepository keyResultRepository;
    private final OkrDataScopeResolver dataScopeResolver;
    private final OkrChangeRecorder changeRecorder;

    /**
     * 由引擎算出建议分（不落库，供预览）。
     *
     * <p>20261010-chenweihua：返回对象而非 BigDecimal，是因为调用方还需要 scoreLevel 与
     * scoreBasis 快照；只返回分数会逼调用方自己再算一遍档位，档位阈值就有两处口径了。
     *
     * <p>三值缺一（尤其 currentValue 为空 = 还没打过卡）时不出分，
     * 但<b>仍返回带快照的对象</b>——「为什么没分」本身也需要可追溯。
     */
    public FeOkrScore computeSuggest(Long keyResultId) {
        FeOkrKeyResult kr = requireKeyResult(keyResultId);

        FeOkrScore score = new FeOkrScore();
        score.setCycleId(kr.getCycleId());
        score.setObjectiveId(kr.getObjectiveId());
        score.setKeyResultId(kr.getId());
        score.setTargetType("key_result");
        score.setOwnerId(kr.getOwnerId());
        score.setDeptId(kr.getDeptId());
        score.setLockedFlag("0");
        score.setDelFlag("0");
        // 引擎口径快照：分数有争议时可直接还原输入，不必去翻 KR 的历史版本
        score.setScoreBasis(buildBasis(kr));

        KrDirectionEnum direction = KrDirectionEnum.ofCode(kr.getDirection());
        BigDecimal suggest = ScoringEngine.calcScore(kr.getStartValue(), kr.getTargetValue(),
                kr.getCurrentValue(), direction);
        score.setSuggestScore(suggest);
        if (suggest != null) {
            score.setScoreLevel(ScoringEngine.levelOf(suggest));
        }
        return score;
    }

    /**
     * 保存引擎建议分（正式落库一条评分记录）。
     *
     * <p>20261010-chenweihua：同一 KR 已存在评分记录时更新而非插入——
     * 一个 KR 在考核周期内只应有一条有效评分，多条会让「这个 KR 到底得几分」有歧义。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long saveSuggest(Long keyResultId) {
        FeOkrScore computed = computeSuggest(keyResultId);
        FeOkrScore exist = scoreRepository.selectByKeyResultId(keyResultId);
        if (exist == null) {
            Long id = scoreRepository.insert(computed);
            changeRecorder.recordCreate(OkrChangeRecorder.TYPE_SCORE, id, computed.getCycleId(),
                    computed, "引擎计算建议分");
            return id;
        }
        if ("1".equals(exist.getLockedFlag())) {
            throw new ServiceException("评分已锁定，不能重新计算");
        }
        Map<String, Object> before = changeRecorder.trace(exist);
        exist.setSuggestScore(computed.getSuggestScore());
        exist.setScoreLevel(computed.getScoreLevel());
        exist.setScoreBasis(computed.getScoreBasis());
        exist.setLockedFlag("0");
        scoreRepository.update(exist);
        changeRecorder.recordFieldChanges(OkrChangeRecorder.TYPE_SCORE, exist.getId(), exist.getCycleId(),
                before, exist, "重新计算引擎建议分");
        return exist.getId();
    }

    /**
     * 人工定稿。
     *
     * <p>20261010-chenweihua：定稿分与建议分不一致时必须说明原因。二者一致时可以不填——
     * 要求「改都没改也要写理由」只会让人复制粘贴，反而稀释了真正需要解释的那些记录的信号。
     *
     * <p>未出分（suggestScore 为空）时<b>禁止定稿</b>：零基线的 KR 若允许直接定稿，
     * 就会有人顺手填个 1.0，考核结果被污染且无法追溯来源。
     */
    @Transactional(rollbackFor = Exception.class)
    public void finalizeScore(Long scoreId, BigDecimal finalScore, String adjustReason, Long scorerId) {
        if (scoreId == null) {
            throw new ServiceException("评分 id 不能为空");
        }
        if (finalScore == null) {
            throw new ServiceException("定稿分不能为空");
        }
        if (finalScore.compareTo(BigDecimal.ZERO) < 0 || finalScore.compareTo(BigDecimal.ONE) > 0) {
            throw new ServiceException("定稿分必须在 0 到 1 之间");
        }
        FeOkrScore score = scoreRepository.selectById(scoreId);
        if (score == null) {
            throw new ServiceException("评分记录不存在或已删除");
        }
        if ("1".equals(score.getLockedFlag())) {
            throw new ServiceException("评分已锁定，不能再修改");
        }
        if (score.getSuggestScore() == null) {
            throw new ServiceException("该关键结果无建议分（可能未打卡或基线不可算），请先补齐数据再定稿");
        }
        boolean adjusted = score.getSuggestScore().compareTo(finalScore) != 0;
        if (adjusted && !StringUtils.hasText(adjustReason)) {
            throw new ServiceException("定稿分与建议分不一致时必须填写改分原因");
        }
        BigDecimal beforeFinalScore = score.getFinalScore();
        score.setFinalScore(finalScore);
        score.setScoreLevel(ScoringEngine.levelOf(finalScore));
        score.setAdjustReason(adjustReason);
        score.setScorerId(scorerId);
        score.setScoreTime(LocalDateTime.now());
        scoreRepository.update(score);
        // 单字段留痕而不是逐字段 diff：定稿是一件事，写成 finalScore/scoreLevel/scorerId/scoreTime
        // 四行会把「改成几分、为什么」这条主线拆碎，且后三行没有任何信息量
        changeRecorder.record(OkrChangeRecorder.TYPE_SCORE, score.getId(), score.getCycleId(),
                ChangeActionEnum.UPDATE, "finalScore",
                changeRecorder.json(beforeFinalScore), changeRecorder.json(finalScore),
                adjusted ? adjustReason : "人工定稿（与建议分一致）");
    }

    /**
     * 锁定评分。
     *
     * <p>20261010-chenweihua：锁定是<b>终态</b>——代表该 KR 的考核结果已归档上报。
     * 不提供解锁方法：需要更正时应当走新的评分记录或管理侧流程，
     * 一个可随时解锁的「锁定」等于没有锁定。
     */
    @Transactional(rollbackFor = Exception.class)
    public void lock(Long scoreId, Long scorerId) {
        FeOkrScore score = requireScore(scoreId);
        if ("1".equals(score.getLockedFlag())) {
            throw new ServiceException("评分已锁定，请勿重复操作");
        }
        if (score.getFinalScore() == null) {
            throw new ServiceException("评分尚未定稿，不能锁定");
        }
        score.setLockedFlag("1");
        score.setLockTime(LocalDateTime.now());
        score.setScorerId(scorerId);
        scoreRepository.update(score);
        changeRecorder.record(OkrChangeRecorder.TYPE_SCORE, score.getId(), score.getCycleId(),
                ChangeActionEnum.LOCK, "lockedFlag",
                changeRecorder.json("0"), changeRecorder.json("1"), "评分锁定，考核结果上报归档");
    }

    /** 查某 KR 的评分 */
    public FeOkrScore detailByKeyResult(Long keyResultId) {
        if (keyResultId == null) {
            throw new ServiceException("关键结果 id 不能为空");
        }
        return scoreRepository.selectByKeyResultId(keyResultId);
    }

    /** 查某周期的全部评分（评分表） */
    public List<FeOkrScore> listByCycle(Long cycleId) {
        if (cycleId == null) {
            throw new ServiceException("周期 id 不能为空");
        }
        return scoreRepository.selectByCycleId(cycleId);
    }

    /** 分页查评分 */
    public PageResult<FeOkrScore> page(int pageNum, int pageSize, Long cycleId,
                                       String targetType, Long deptId) {
        return scoreRepository.selectPage(pageNum, pageSize, cycleId, targetType, deptId);
    }

    /**
     * 周期评分表（方案 §4 M6「权重汇总、评分表导出」）。
     *
     * <p>20261010-chenweihua：<b>只返回「有分可算」的行</b>。
     * 未出分的 KR（典型是 0 基线，引擎刻意不出分）如果留在表里、
     * 加权时又当 0 处理，就会把整个周期分数往下拽——那等于用「无法评定」
     * 去惩罚一个本来就没法评定的 KR。正确做法是整条剔除，并让调用方
     * 通过 {@code totalKeyResults} 与行数之差看出「有几个没算进去」。
     *
     * <p>未定稿的行取建议分：评分中周期里绝大多数 KR 只有建议分，
     * 当作 0 会把「还没评分」静默变成「得了 0 分」，这是最难发现的一类错。
     *
     * @param cycleId 周期 id
     * @return 按加权分数降序的评分行，无数据时返回空表
     */
    public List<CycleScoreRow> scoreSheet(Long cycleId) {
        if (cycleId == null) {
            throw new ServiceException("周期 id 不能为空");
        }
        OkrDataScopeApplier scope = dataScopeResolver.applierDefault();
        if (scope.deniesAll()) {
            // 评分表逐行带 ownerId / deptId / 分数，是比看板更敏感的明细，
            // 拿不到可见范围时必须整表返回空，而不是照常算
            return List.of();
        }
        List<FeOkrKeyResult> keyResults = keyResultRepository.selectByCycleId(cycleId).stream()
                // 20261010-chenweihua（M10 接线）：评分属于绩效信息，
                // 跨部门可见性必须与目标/KR 一致，否则会出现
                // 「目标看不到但分数查得到」这种绕过路径
                .filter(kr -> scope.allowsDept(kr.getDeptId()) || scope.allowsOwner(kr.getOwnerId()))
                .toList();
        if (keyResults.isEmpty()) {
            return List.of();
        }
        List<Long> krIds = keyResults.stream().map(FeOkrKeyResult::getId).toList();
        Map<Long, FeOkrScore> scoreByKr = new HashMap<>();
        for (FeOkrScore s : scoreRepository.selectByKeyResultIds(krIds)) {
            if (s.getKeyResultId() != null) {
                scoreByKr.put(s.getKeyResultId(), s);
            }
        }

        List<CycleScoreRow> rows = new ArrayList<>();
        BigDecimal totalWeight = BigDecimal.ZERO;
        for (FeOkrKeyResult kr : keyResults) {
            FeOkrScore s = scoreByKr.get(kr.getId());
            if (s == null) {
                continue;
            }
            boolean finalized = s.getFinalScore() != null;
            BigDecimal effective = finalized ? s.getFinalScore() : s.getSuggestScore();
            if (effective == null) {
                // 建议分与定稿分都没有 = 引擎未出分（0 基线等），剔除
                continue;
            }
            BigDecimal weight = kr.getWeight() == null ? BigDecimal.ONE : kr.getWeight();
            totalWeight = totalWeight.add(weight);
            // share 先占位为 1，循环结束后统一按 totalWeight 归一化（此处还不知道总量）
            rows.add(new CycleScoreRow(kr.getId(), kr.getObjectiveId(), kr.getTitle(),
                    kr.getOwnerId(), kr.getDeptId(), weight,
                    s.getSuggestScore(), s.getFinalScore(), effective,
                    finalized, "1".equals(s.getLockedFlag()),
                    ScoringEngine.levelOf(effective), BigDecimal.ONE));
        }
        if (rows.isEmpty()) {
            return List.of();
        }
        // 权重归一化：weight 是 0-100 的绝对权重（见 DDL 注释），
        // 直接乘会得到 0-100 的分而不是 0-1 的分。归一化后 weightedScore 才是分数本身，
        // 各行相加即为周期总分，不必再除一次
        //
        // ⚠️ 全零权重必须退化为等权：fe_okr_key_result.weight 是 NOT NULL DEFAULT 0，
        // 「一个周期里所有 KR 权重都是 0」是真实可达的状态（新建 KR 未填权重）。
        // 直接除以 totalWeight 会抛 ArithmeticException 把整个评分表接口打挂 ——
        // 而这时候最该被看到的就是这张表。退化为等权至少给出一个可解释的分数。
        BigDecimal total = totalWeight.compareTo(BigDecimal.ZERO) == 0
                ? BigDecimal.valueOf(rows.size())
                : totalWeight;
        List<CycleScoreRow> normalized = new ArrayList<>(rows.size());
        for (CycleScoreRow row : rows) {
            BigDecimal shareBase = totalWeight.compareTo(BigDecimal.ZERO) == 0
                    ? BigDecimal.ONE
                    : row.weight();
            normalized.add(row.withShare(shareBase.divide(total, 6, RoundingMode.HALF_UP)));
        }
        // 加权分降序：评分表的第一屏应当是「最高的和最低的」，与明细顺序无关
        normalized.sort(Comparator.comparing(CycleScoreRow::weightedScore).reversed());
        return normalized;
    }

    /**
     * 按目标汇总周期分数（目标级加权平均）。
     *
     * <p>20261010-chenweihua：与 {@link ObjectiveApplicationService} 的进度加权
     * 保持同一口径（权重取 KR 权重，缺失按 1），否则「进度 80% 但得分 60%」
     * 这类现象会被误当成 bug 去查。
     *
     * @param cycleId 周期 id
     * @return 目标 id → 目标分；无数据的周期返回空 Map
     */
    public Map<Long, BigDecimal> objectiveScoreSummary(Long cycleId) {
        Map<Long, BigDecimal[]> acc = new HashMap<>();
        for (CycleScoreRow row : scoreSheet(cycleId)) {
            if (row.objectiveId() == null) {
                continue;
            }
            BigDecimal[] bucket = acc.computeIfAbsent(row.objectiveId(),
                    k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
            bucket[0] = bucket[0].add(row.effectiveScore().multiply(row.weight()));
            bucket[1] = bucket[1].add(row.weight());
        }
        Map<Long, BigDecimal> result = new LinkedHashMap<>();
        acc.forEach((objectiveId, bucket) -> {
            if (bucket[1].compareTo(BigDecimal.ZERO) > 0) {
                result.put(objectiveId, bucket[0].divide(bucket[1], 4, RoundingMode.HALF_UP));
            }
        });
        return result;
    }

    /**
     * 周期评分表的一行。
     *
     * <p>20261010-chenweihua：{@code weight} 是库里存的绝对权重（0-100），
     * {@code weightShare} 是在本周期已出分 KR 中归一化后的占比（合计 1）。
     * 两个都留着是因为它们的用途不同：展示要给人看「这个 KR 占 30 分权重」，
     * 计算要用占比。只留绝对权重会诱使调用方直接相乘得到 0-100 的分，
     * 这种事在只有一个 KR 时看起来是对的（100 × 0.8 = 80，恰好像 80 分）。
     *
     * <p>{@code weightedScore} = effectiveScore × weightShare，即该行对周期总分的贡献。
     * 所有行的 weightedScore 之和就是周期加权总分，不需要再除一次分母。
     */
    public record CycleScoreRow(Long keyResultId, Long objectiveId, String title,
                                Long ownerId, Long deptId, BigDecimal weight,
                                BigDecimal suggestScore, BigDecimal finalScore,
                                BigDecimal effectiveScore, boolean finalized, boolean locked,
                                String scoreLevel, BigDecimal weightShare) {

        /** 该行对周期总分的贡献 = 实际分 × 归一化占比；各行之和即周期总分 */
        public BigDecimal weightedScore() {
            return effectiveScore.multiply(weightShare);
        }

        /** 归一化占比（构造时还不知道总权重，故用副本方式补上） */
        CycleScoreRow withShare(BigDecimal share) {
            return new CycleScoreRow(keyResultId, objectiveId, title, ownerId, deptId, weight,
                    suggestScore, finalScore, effectiveScore, finalized, locked, scoreLevel, share);
        }
    }

    private FeOkrScore requireScore(Long scoreId) {
        if (scoreId == null) {
            throw new ServiceException("评分 id 不能为空");
        }
        FeOkrScore score = scoreRepository.selectById(scoreId);
        if (score == null) {
            throw new ServiceException("评分记录不存在或已删除");
        }
        return score;
    }

    private FeOkrKeyResult requireKeyResult(Long keyResultId) {
        if (keyResultId == null) {
            throw new ServiceException("关键结果 id 不能为空");
        }
        FeOkrKeyResult kr = keyResultRepository.selectById(keyResultId);
        if (kr == null) {
            throw new ServiceException("关键结果不存在或已删除");
        }
        return kr;
    }

    /**
     * 构造引擎口径快照。
     * 20261010-chenweihua：手写 JSON 而不引 ObjectMapper——字段固定四个、
     * 数值可控（BigDecimal.toString 无特殊字符），引 JSON 库只会增加一层不会失败的序列化。
     */
    private String buildBasis(FeOkrKeyResult kr) {
        return "{\"start\":" + String.valueOf(kr.getStartValue())
                + ",\"target\":" + String.valueOf(kr.getTargetValue())
                + ",\"current\":" + String.valueOf(kr.getCurrentValue())
                + ",\"direction\":\"" + kr.getDirection() + "\"}";
    }
}
