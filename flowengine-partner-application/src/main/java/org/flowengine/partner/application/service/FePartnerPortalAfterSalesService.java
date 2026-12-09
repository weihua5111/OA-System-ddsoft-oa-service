package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerPortalAfterSalesCmd;
import org.flowengine.partner.application.cmd.PartnerPortalAfterSalesHandleCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPortalAfterSales;

/**
 * 门户售后应用服务（退货 / 换货 / 索赔）。
 * 门户侧：page / create / cancel；平台侧：handle。
 * 申请守卫：合格伙伴 → 订单存在且属本伙伴 → 已发货/已收货 → 无未完结售后单 → 类型 → 原因 → 数量/金额。
 */
public interface FePartnerPortalAfterSalesService {

    /** 分页（partnerId 非空时按门户伙伴身份裁剪） */
    PageResult<FePartnerPortalAfterSales> page(int pageNum, int pageSize, Long partnerId);

    /** 提交售后申请，返回新 id */
    Long create(PartnerPortalAfterSalesCmd cmd);

    /** 撤销售后单（仅待处理），返回成功文案 */
    String cancel(Long id);

    /** 平台处理售后单（受理 / 驳回 / 完结），返回成功文案 */
    String handle(Long id, PartnerPortalAfterSalesHandleCmd cmd);
}
