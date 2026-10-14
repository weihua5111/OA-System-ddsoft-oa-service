package org.flowengine.workflow.domain.model.opinion;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 意见评分领域模型（对应 fe_workflow_opinion_score 表）。
 *
 * <p>20261014-A0-2 第 6 批新增：OpinionScoreApplicationService 由直连
 * OpinionScoreMapper 改为走 OpinionScoreRepository 端口后，PO 不再出
 * infrastructure，按 OpinionScorePO 字段集（含顺序）平移到领域模型。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Data
public class OpinionScore {

    /** 主键 */
    private Long id;

    /** 意见ID */
    private String opinionId;

    /** 评分用户ID */
    private Long userId;

    /** 评分用户名称 */
    private String userName;

    /** 评分星级(1-5) */
    private Integer score;

    /** 评分类型: STAR-星级, LIKE-点赞 */
    private String scoreType;

    /** 评分时间 */
    private LocalDateTime createTime;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;
}
