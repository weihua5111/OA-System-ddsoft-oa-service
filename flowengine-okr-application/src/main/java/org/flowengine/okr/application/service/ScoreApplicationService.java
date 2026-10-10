package org.flowengine.okr.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;
import org.flowengine.okr.domain.entity.FeOkrScore;
import org.flowengine.okr.domain.enums.KrDirectionEnum;
import org.flowengine.okr.domain.repository.FeOkrKeyResultRepository;
import org.flowengine.okr.domain.repository.FeOkrScoreRepository;
import org.flowengine.okr.domain.service.ScoringEngine;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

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
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ScoreApplicationService {

    private final FeOkrScoreRepository scoreRepository;
    private final FeOkrKeyResultRepository keyResultRepository;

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
            return scoreRepository.insert(computed);
        }
        if ("1".equals(exist.getLockedFlag())) {
            throw new ServiceException("评分已锁定，不能重新计算");
        }
        exist.setSuggestScore(computed.getSuggestScore());
        exist.setScoreLevel(computed.getScoreLevel());
        exist.setScoreBasis(computed.getScoreBasis());
        exist.setLockedFlag("0");
        scoreRepository.update(exist);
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
        score.setFinalScore(finalScore);
        score.setScoreLevel(ScoringEngine.levelOf(finalScore));
        score.setAdjustReason(adjustReason);
        score.setScorerId(scorerId);
        score.setScoreTime(LocalDateTime.now());
        scoreRepository.update(score);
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
