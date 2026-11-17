package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerPriceBindPolicyCmd;
import org.flowengine.partner.application.cmd.PartnerPriceChangeCmd;
import org.flowengine.partner.application.cmd.PartnerPriceChangeReviewCmd;
import org.flowengine.partner.application.cmd.PartnerPriceItemCmd;
import org.flowengine.partner.application.dto.PartnerPriceConsistencyDTO;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPriceChange;
import org.flowengine.partner.domain.entity.FePartnerPriceItem;
import org.flowengine.partner.domain.query.FePartnerPriceItemQuery;

import java.util.List;

/**
 * 价盘应用服务（契约 03 卷 §3.4 专项族 pricebook，company 档）。
 * 20261116-chenweihua：价盘跨分公司统一，豁免 owner 收敛；不建契约外通用 CRUD，
 * 价格修改一律走 change / change/review 审批动作。
 */
public interface FePartnerPricebookService {

    /** 价盘分页（company 档，无归属收敛） */
    PageResult<FePartnerPriceItem> page(int pageNum, int pageSize, FePartnerPriceItemQuery query);

    /** 指定价盘的变更申请列表（applied_at DESC） */
    List<FePartnerPriceChange> changes(Long priceId);

    /** 新建价盘（SKU 唯一/三档价格/层级/有效期校验；status=draft），返回主键 */
    Long create(PartnerPriceItemCmd cmd);

    /** 价格变更申请（层级投影 + 促销四守卫 + 同字段 pending 查重），返回成功文案 */
    String applyChange(PartnerPriceChangeCmd cmd);

    /** 价格变更审核（通过回写价盘对应字段与促销期），返回成功文案 */
    String reviewChange(PartnerPriceChangeReviewCmd cmd);

    /** 绑定返利政策（仅生效中的政策），返回成功文案 */
    String bindPolicy(Long priceId, PartnerPriceBindPolicyCmd cmd);

    /** 启用价盘（仅草稿 + 已绑政策 + 有效期未过），返回成功文案 */
    String activate(Long priceId);

    /** 价盘一致性结论（只输出有异常的 SKU，9 判定） */
    List<PartnerPriceConsistencyDTO> consistency();
}
