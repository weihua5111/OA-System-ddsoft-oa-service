package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerPortalOrderCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPortalOrder;

/**
 * 伙伴订单应用服务（契约 05 卷 §5.6 专项族 portal：list/create/submit/cancel/confirm-receive）。
 * 门户身份裁剪（列表按 partnerId）；准入须合格伙伴；
 * 草稿提货价 portalPriceOf；confirmed/shipped 由平台侧落，门户自助只做 submit/cancel/confirm-receive。
 */
public interface FePartnerPortalOrderService {

    /** 分页（partnerId 非空时按门户伙伴身份裁剪） */
    PageResult<FePartnerPortalOrder> page(int pageNum, int pageSize, Long partnerId);

    /** 创建草稿订单，返回新 id */
    Long create(PartnerPortalOrderCmd cmd);

    /** 提交草稿订单，返回成功文案 */
    String submit(Long id);

    /** 取消订单（原因必填），返回成功文案 */
    String cancel(Long id, String reason);

    /** 确认收货（仅已发货），返回成功文案 */
    String confirmReceive(Long id);

    /** 平台确认订单（仅待确认），返回成功文案 */
    String confirm(Long id);

    /** 平台发货（仅已确认，物流单号必填），返回成功文案 */
    String ship(Long id, String trackingNo);
}