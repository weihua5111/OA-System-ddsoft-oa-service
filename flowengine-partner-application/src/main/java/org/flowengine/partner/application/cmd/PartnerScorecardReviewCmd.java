package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 记分卡复核入参（契约 05 卷 §5.3 POST /partner/performance/scorecard/{id}/review）。
 *
 * <p>20261116-chenweihua：仅 reviewing 可复核；复核人 ≠ 评分人；
 * approved=false 打回 scoring 并清空复核留痕，返回成功+「复核未通过，已打回评分环节」；
 * approved 缺省/null 按不通过处理（demo submitReview 逐字）。</p>
 */
@Data
public class PartnerScorecardReviewCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 记分卡 id（路径传入，控制器回填） */
    private Long id;
    /** 复核人（必填，不得与评分人相同） */
    private String reviewer;
    /** 复核意见（必填） */
    private String opinion;
    /** 是否通过（true 通过 / false 或缺省打回） */
    private Boolean approved;
}
