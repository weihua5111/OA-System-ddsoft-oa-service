package org.flowengine.okr.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.translation.annotation.Translation;
import org.flowengine.common.translation.constant.TransConstant;
import org.flowengine.okr.domain.service.ScoringEngine;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 评分记录。
 * 两阶段定稿（suggest_score 引擎算 → final_score 人定稿）。
 *
 * <p>两列分开存是为了让「人工改了多少、为什么改」永久可追溯。若只有一个 score 列，
 * 人一旦覆盖，引擎口径到底算对没算对就再也无法事后校验——而这恰恰是季度复盘
 * 最需要回答的问题。
 *
 * <p>score_basis 存引擎算分时的三值快照（jsonb）：分数异常时可直接还原当时输入，
 * 不用去翻 KR 的历史版本。
 */
@Data
@Accessors(chain = true)
public class FeOkrScore implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long cycleId;

    private Long objectiveId;

    private Long keyResultId;

    /** objective 目标级 / key_result 关键结果级 */
    private String targetType;

    private Long ownerId;

    /** 负责人姓名（展示字段，无表列，由 owner_id 翻译而来，口径见 FeOkrObjective#ownerName） */
    @Translation(type = TransConstant.USER_ID_TO_NICKNAME, mapper = "ownerId")
    private String ownerName;

    private Long deptId;

    /** 引擎建议分 0-1 */
    private BigDecimal suggestScore;

    /** 人工定稿分 0-1 */
    private BigDecimal finalScore;

    /** excellent / good / poor */
    private String scoreLevel;

    /** 引擎口径快照 jsonb：{"start":..,"target":..,"current":..} */
    private String scoreBasis;

    private String adjustReason;

    /** 1 已锁定 */
    private String lockedFlag;

    private LocalDateTime lockTime;

    private Long scorerId;

    private LocalDateTime scoreTime;

    private String delFlag;

    private String tenantId;

    private Integer version;

    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;

    // ==================== 领域规则 ====================

    /** 是否已锁定。锁定是终态，代表考核结果已归档上报；各入口拒绝文案由调用方给出。 */
    public boolean isLocked() {
        return "1".equals(lockedFlag);
    }

    /**
     * 定稿分入参校验：必填且在 0 到 1 之间。
     * 静态方法，供调用方在查库之前先拦非法入参（保持原校验顺序）。
     */
    public static void validateFinalScore(BigDecimal finalScore) {
        if (finalScore == null) {
            throw new ServiceException("定稿分不能为空");
        }
        if (finalScore.compareTo(BigDecimal.ZERO) < 0 || finalScore.compareTo(BigDecimal.ONE) > 0) {
            throw new ServiceException("定稿分必须在 0 到 1 之间");
        }
    }

    /**
     * 应用引擎建议分：建议分、档位、口径快照一起落，锁定标记复位为 '0'。
     * 调用方已保证未锁定（锁定态拒绝重算）。
     */
    public void applySuggestFrom(FeOkrScore computed) {
        this.suggestScore = computed.getSuggestScore();
        this.scoreLevel = computed.getScoreLevel();
        this.scoreBasis = computed.getScoreBasis();
        this.lockedFlag = "0";
    }

    /**
     * 人工定稿：锁定态禁改；未出分禁止定稿（零基线 KR 若允许直接定稿，
     * 会有人顺手填 1.0 污染考核且无法追溯）；改分必须说明原因，
     * 与建议分一致时可不填（要求「改都没改也写理由」只会稀释真正需要解释的信号）。
     * 档位由定稿分派生，定稿人/时间一起落。
     *
     * @return 是否改了分（定稿分与建议分不一致），调用方留痕要用
     */
    public boolean finalizeWith(BigDecimal finalScore, String adjustReason, Long scorerId) {
        if (isLocked()) {
            throw new ServiceException("评分已锁定，不能再修改");
        }
        if (suggestScore == null) {
            throw new ServiceException("该关键结果无建议分（可能未打卡或基线不可算），请先补齐数据再定稿");
        }
        boolean adjusted = suggestScore.compareTo(finalScore) != 0;
        if (adjusted && StringUtils.isBlank(adjustReason)) {
            throw new ServiceException("定稿分与建议分不一致时必须填写改分原因");
        }
        this.finalScore = finalScore;
        this.scoreLevel = ScoringEngine.levelOf(finalScore);
        this.adjustReason = adjustReason;
        this.scorerId = scorerId;
        this.scoreTime = LocalDateTime.now();
        return adjusted;
    }

    /**
     * 锁定评分：已锁定拒绝重复操作；尚未定稿不能锁定。
     * 不提供解锁——一个可随时解锁的「锁定」等于没有锁定。
     */
    public void lockWith(Long scorerId) {
        if (isLocked()) {
            throw new ServiceException("评分已锁定，请勿重复操作");
        }
        if (finalScore == null) {
            throw new ServiceException("评分尚未定稿，不能锁定");
        }
        this.lockedFlag = "1";
        this.lockTime = LocalDateTime.now();
        this.scorerId = scorerId;
    }
}
