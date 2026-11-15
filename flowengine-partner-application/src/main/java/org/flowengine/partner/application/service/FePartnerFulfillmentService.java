package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerAsnCmd;
import org.flowengine.partner.application.cmd.PartnerAsnReceiveCmd;
import org.flowengine.partner.application.cmd.PartnerMilestoneCmd;
import org.flowengine.partner.application.cmd.PartnerOrderChangeCmd;
import org.flowengine.partner.application.cmd.PartnerOrderChangeReviewCmd;
import org.flowengine.partner.application.cmd.PartnerOrderCmd;
import org.flowengine.partner.application.cmd.PartnerOrderConfirmCmd;
import org.flowengine.partner.application.cmd.PartnerQcCmd;
import org.flowengine.partner.application.dto.PartnerDeliveryBriefDTO;
import org.flowengine.partner.application.dto.PartnerPurchaseOrderBriefDTO;
import org.flowengine.partner.application.dto.PartnerQualityCheckBriefDTO;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerAsn;
import org.flowengine.partner.domain.entity.FePartnerDeliveryMilestone;
import org.flowengine.partner.domain.entity.FePartnerOrderChange;
import org.flowengine.partner.domain.entity.FePartnerPurchaseOrder;
import org.flowengine.partner.domain.entity.FePartnerQualityCheck;
import org.flowengine.partner.domain.query.FePartnerAsnQuery;
import org.flowengine.partner.domain.query.FePartnerDeliveryMilestoneQuery;
import org.flowengine.partner.domain.query.FePartnerOrderChangeQuery;
import org.flowengine.partner.domain.query.FePartnerPurchaseOrderQuery;
import org.flowengine.partner.domain.query.FePartnerQualityCheckQuery;

import java.util.List;

/**
 * 履约域应用服务（契约 02 卷 §2.3 专项族 fulfillment + §2.1 通用桥接 purchaseOrder/delivery/qualityCheck）。
 *
 * <p>20261115-chenweihua：业务规则精确复刻前端 demo/fulfillment.ts 真源 ——
 * 建单（草稿）→ 确认（落「订单确认」里程碑）→ 里程碑 → ASN 收货（回写累计收货量与订单状态）
 * → 质检（让步留痕、不合格拒收）→ 变更申请 → 审批回写订单。派生口径统一走 {@code FulfillmentCalc}。
 *
 * <p>专项接口返回完整实体（items 数组），通用桥接返回简化投影 DTO，共用同一批专项表。
 * 订单为独立 owner 档，里程碑/ASN/质检/变更的 owner/dept 随订单继承。
 */
public interface FePartnerFulfillmentService {

    // ==================== 采购订单 ====================

    PageResult<FePartnerPurchaseOrder> pageOrder(int pageNum, int pageSize, FePartnerPurchaseOrderQuery query);

    /** 通用桥接 /partner/purchaseOrder 简化投影 */
    PageResult<PartnerPurchaseOrderBriefDTO> pageOrderBrief(int pageNum, int pageSize, FePartnerPurchaseOrderQuery query);

    FePartnerPurchaseOrder detailOrder(Long id);

    Long createOrder(PartnerOrderCmd cmd);

    void updateOrder(PartnerOrderCmd cmd);

    void removeOrder(List<Long> ids);

    /** 确认订单：草稿 → 已确认，并落「订单确认」里程碑 */
    void confirmOrder(PartnerOrderConfirmCmd cmd);

    // ==================== 交付里程碑 ====================

    PageResult<FePartnerDeliveryMilestone> pageMilestone(int pageNum, int pageSize, FePartnerDeliveryMilestoneQuery query);

    List<FePartnerDeliveryMilestone> milestonesByOrder(Long poId);

    Long addMilestone(PartnerMilestoneCmd cmd);

    // ==================== ASN 到货 ====================

    PageResult<FePartnerAsn> pageAsn(int pageNum, int pageSize, FePartnerAsnQuery query);

    /** 通用桥接 /partner/delivery 简化投影（由 ASN 投影） */
    PageResult<PartnerDeliveryBriefDTO> pageDeliveryBrief(int pageNum, int pageSize, FePartnerAsnQuery query);

    FePartnerAsn detailAsn(Long id);

    List<FePartnerAsn> asnsByOrder(Long poId);

    Long createAsn(PartnerAsnCmd cmd);

    void updateAsn(PartnerAsnCmd cmd);

    void removeAsn(List<Long> ids);

    /** 收货确认：回写 ASN 收货量与订单累计收货量/状态 */
    void receiveAsn(PartnerAsnReceiveCmd cmd);

    // ==================== 质检 ====================

    PageResult<FePartnerQualityCheck> pageQc(int pageNum, int pageSize, FePartnerQualityCheckQuery query);

    /** 通用桥接 /partner/qualityCheck 简化投影 */
    PageResult<PartnerQualityCheckBriefDTO> pageQcBrief(int pageNum, int pageSize, FePartnerQualityCheckQuery query);

    FePartnerQualityCheck detailQc(Long id);

    List<FePartnerQualityCheck> checksByOrder(Long poId);

    /** 质检登记：不合格且不让步 → ASN 拒收；让步必须留理由 */
    String finishQc(PartnerQcCmd cmd);

    void updateQc(PartnerQcCmd cmd);

    void removeQc(List<Long> ids);

    // ==================== 订单变更 ====================

    PageResult<FePartnerOrderChange> pageChange(int pageNum, int pageSize, FePartnerOrderChangeQuery query);

    List<FePartnerOrderChange> changesByOrder(Long poId);

    /** 申请变更：变更次数 +1，等待审批 */
    Long applyChange(PartnerOrderChangeCmd cmd);

    /** 审批变更：通过后按类型回写订单（qty/price 改首行重算总额，delivery 改承诺交期），订单 version +1 */
    String reviewChange(PartnerOrderChangeReviewCmd cmd);
}
