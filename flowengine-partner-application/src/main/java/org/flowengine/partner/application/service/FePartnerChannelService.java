package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerSelloutActionCmd;
import org.flowengine.partner.application.cmd.PartnerSelloutCmd;
import org.flowengine.partner.application.cmd.PartnerStoreCloseCmd;
import org.flowengine.partner.application.cmd.PartnerStoreExpandCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPosMonthly;
import org.flowengine.partner.domain.entity.FePartnerSelloutOrder;
import org.flowengine.partner.domain.entity.FePartnerTerminalStore;
import org.flowengine.partner.domain.query.FePartnerPosMonthlyQuery;
import org.flowengine.partner.domain.query.FePartnerSelloutOrderQuery;
import org.flowengine.partner.domain.query.FePartnerTerminalStoreQuery;

/**
 * 渠道门店与报单应用服务（契约 03 卷 §3.3 专项族 channel）。
 * 20261116-chenweihua：父伙伴 owner 档子资源；契约无门店 create/update/delete 端点，
 * 门店主数据由运维导入，本服务只承接 list 与扩铺/闭店/重开/报单流转动作。
 */
public interface FePartnerChannelService {

    /** 终端门店分页 */
    PageResult<FePartnerTerminalStore> storePage(int pageNum, int pageSize, FePartnerTerminalStoreQuery query);

    /** 终端动销订单分页 */
    PageResult<FePartnerSelloutOrder> selloutPage(int pageNum, int pageSize, FePartnerSelloutOrderQuery query);

    /** POS 月度汇总分页 */
    PageResult<FePartnerPosMonthly> posPage(int pageNum, int pageSize, FePartnerPosMonthlyQuery query);

    /** 终端报单（checkSellout 累积校验 + 门店最近报单日期维护），返回成功文案 */
    String createSellout(PartnerSelloutCmd cmd);

    /** 发货（仅待发货），返回成功文案 */
    String ship(PartnerSelloutActionCmd cmd);

    /** 签收（仅已发货），返回成功文案 */
    String receive(PartnerSelloutActionCmd cmd);

    /** 退货（仅已签收；回写当月 POS returns），返回成功文案 */
    String returnOrder(PartnerSelloutActionCmd cmd);

    /** 扩铺（coveredSkus=min(target,covered+4)），返回成功文案（含铺货率百分比） */
    String expand(Long storeId, PartnerStoreExpandCmd cmd);

    /** 闭店（原因必填），返回成功文案 */
    String close(PartnerStoreCloseCmd cmd);

    /** 重开（闭店/装修中 → 营业中，清闭店原因），返回成功文案（按原状态分支） */
    String reopen(PartnerStoreCloseCmd cmd);
}
