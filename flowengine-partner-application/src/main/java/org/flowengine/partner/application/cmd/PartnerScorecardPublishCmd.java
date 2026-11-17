package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 记分卡发布入参（契约 05 卷 §5.3 POST /partner/performance/scorecard/{id}/publish）。
 *
 * <p>20261116-chenweihua：仅 reviewing 且已完成复核（reviewedAt 非空）可发布；
 * 发布人/发布意见必填；发布成功文案带后端判定的绩效等级（demo publishScorecard 逐字）。</p>
 */
@Data
public class PartnerScorecardPublishCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 记分卡 id（路径传入，控制器回填） */
    private Long id;
    /** 发布人（必填） */
    private String publisher;
    /** 发布意见（必填） */
    private String opinion;
}
