package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * QBR 发布动作入参（契约 01 卷 §1.3 POST /partner/qbrReview/publish）。
 * 20261116-chenweihua：置 status='published'，无状态守卫（忠实 demo publishQbr）；
 * P0 仅置状态，门户同步后续接入。
 */
@Data
public class PartnerQbrPublishCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
}