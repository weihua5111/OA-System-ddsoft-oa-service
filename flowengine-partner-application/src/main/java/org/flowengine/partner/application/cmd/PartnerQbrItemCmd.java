package org.flowengine.partner.application.cmd;

import lombok.Data;
import org.flowengine.partner.domain.entity.PartnerQbrItem;

import java.io.Serial;
import java.io.Serializable;

/**
 * QBR 改进项保存入参（契约 01 卷 §1.3 POST /partner/qbrReview/item）。
 * 20261116-chenweihua：按 item.id 对 items JSON 数组 upsert（存在整项替换、不存在追加）；
 * item.status ∈ open|doing|done|closed；未闭环口径 = open|doing。
 */
@Data
public class PartnerQbrItemCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 所属 QBR 评审 id */
    private Long qbrId;

    /** 改进项（7 字段：id/title/category/owner/due/status/conclusion） */
    private PartnerQbrItem item;
}