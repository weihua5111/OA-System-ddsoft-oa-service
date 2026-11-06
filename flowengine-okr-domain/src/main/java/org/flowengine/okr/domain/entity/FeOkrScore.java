package org.flowengine.okr.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;

import org.flowengine.common.translation.annotation.Translation;
import org.flowengine.common.translation.constant.TransConstant;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 评分记录。
 * 20261010-chenweihua：两阶段定稿（suggest_score 引擎算 → final_score 人定稿）。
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
}
