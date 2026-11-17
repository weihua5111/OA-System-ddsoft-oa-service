package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerPortalInquiryCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPortalInquiry;

/**
 * 门户询价应用服务（契约 05 卷 §5.6 专项族 portal：list/create/accept 三端点）。
 * 20261116-chenweihua：门户身份裁剪（列表按 partnerId）；准入须合格伙伴；
 * 接受报价跨资源生成订单（注入订单端口），询价闭环置 closed。
 */
public interface FePartnerPortalInquiryService {

    /** 分页（partnerId 非空时按门户伙伴身份裁剪） */
    PageResult<FePartnerPortalInquiry> page(int pageNum, int pageSize, Long partnerId);

    /** 门户询价，返回新 id */
    Long create(PartnerPortalInquiryCmd cmd);

    /** 接受报价：生成待确认订单并闭环询价，返回成功文案 */
    String accept(Long id);
}