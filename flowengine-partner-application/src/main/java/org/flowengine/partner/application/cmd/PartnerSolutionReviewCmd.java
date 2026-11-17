package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 联合方案审批入参（契约 05 卷 §5.2 POST /partner/opportunity/solution/{id}/review）。
 *
 * <p>20261116-chenweihua：仅 reviewing 可审批；复核人不得与提交人相同（防自批自审）；
 * approve=true 时再过一遍分成校验，不通过拦截；approve 缺省/null 按驳回处理。</p>
 */
@Data
public class PartnerSolutionReviewCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 方案 id（路径传入，控制器回填） */
    private Long id;
    /** 是否通过（true 通过 / false 或缺省驳回） */
    private Boolean approve;
    /** 复核人（必填，不得与提交人相同） */
    private String reviewer;
    /** 审批意见（必填） */
    private String note;
}