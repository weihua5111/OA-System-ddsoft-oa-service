package org.flowengine.partner.procurement.application.view;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 专家打分用匿名投标人选项（契约 06 卷 §6.6 expert/evaluation/{id}/bid-options）。
 * 20261117-chenweihua：label = 「投标人 {bidId尾3位}」，value = bidId；不暴露供应商名称。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@Data
@Accessors(chain = true)
public class BidOption {

    private String label;
    private String value;
}