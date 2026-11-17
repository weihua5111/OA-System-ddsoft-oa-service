package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerAuthReasonCmd;
import org.flowengine.partner.application.cmd.PartnerAuthRenewalCmd;
import org.flowengine.partner.application.cmd.PartnerAuthRenewalReviewCmd;
import org.flowengine.partner.application.cmd.PartnerAuthorizationCmd;
import org.flowengine.partner.application.cmd.PartnerChannelOrderCmd;
import org.flowengine.partner.application.cmd.PartnerChannelOrderSettleCmd;
import org.flowengine.partner.application.dto.PartnerAuthHealthDTO;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerAuthRenewal;
import org.flowengine.partner.domain.entity.FePartnerAuthorization;
import org.flowengine.partner.domain.query.FePartnerAuthorizationQuery;

import java.util.List;

/**
 * 经销授权应用服务（契约 03 卷 §3.2 专项族 authorization，承接全部 /partner/authorization/* 路径）。
 * 20261116-chenweihua：父伙伴 owner 档子资源；动作类方法返回成功文案（控制器 R.ok(msg)）。
 */
public interface FePartnerAuthorizationService {

    /** 分页（行内填充 partnerName，附录 A.100.5 完整形） */
    PageResult<FePartnerAuthorization> page(int pageNum, int pageSize, FePartnerAuthorizationQuery query);

    /** 详情（含 partnerName） */
    FePartnerAuthorization detail(Long id);

    /** 新建授权（合格伙伴/重叠查重/额度进 credit 台账副作用），返回主键 */
    Long create(PartnerAuthorizationCmd cmd);

    /** 修改授权（partnerId 不可变更；重跑区域/产品线/日期/额度/重叠校验） */
    void update(PartnerAuthorizationCmd cmd);

    /** 批量逻辑删除 */
    void remove(List<Long> ids);

    /** 指定授权的续期申请列表（applied_at DESC） */
    List<FePartnerAuthRenewal> renewals(Long authId);

    /** 续期申请，返回成功文案 */
    String applyRenewal(PartnerAuthRenewalCmd cmd);

    /** 续期审核（复核人≠申请人；通过回写授权失效日），返回成功文案 */
    String reviewRenewal(PartnerAuthRenewalReviewCmd cmd);

    /** 暂停授权，返回成功文案 */
    String suspend(PartnerAuthReasonCmd cmd);

    /** 解除暂停（已过期则置 expired 并提示走续期），返回成功文案 */
    String resume(PartnerAuthReasonCmd cmd);

    /** 终止授权，返回成功文案 */
    String terminate(PartnerAuthReasonCmd cmd);

    /** 渠道下单（checkOrder 全套校验 + 额度占用），返回成功文案 */
    String placeOrder(PartnerChannelOrderCmd cmd);

    /** 渠道订单结清（释放额度），返回成功文案 */
    String settleOrder(PartnerChannelOrderSettleCmd cmd);

    /** 授权健康结论（只输出有异常的授权，5 判定） */
    List<PartnerAuthHealthDTO> health(String scope);
}
