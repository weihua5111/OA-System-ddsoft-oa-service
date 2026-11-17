package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 商机复盘补录入参（契约 05 卷 §5.2 POST /partner/opportunity/{id}/review）。
 *
 * <p>20261116-chenweihua：仅已关闭且无复盘的商机可补录；result 取商机当前 stage，不改商机。
 * 动作 cmd 不带 version。</p>
 */
@Data
public class PartnerOppReviewCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 商机 id（路径传入，控制器回填） */
    private Long id;
    /** 赢单/丢单原因（必填） */
    private String reason;
    /** 经验教训（必填） */
    private String lessons;
    /** 复盘人（必填） */
    private String reviewer;
}