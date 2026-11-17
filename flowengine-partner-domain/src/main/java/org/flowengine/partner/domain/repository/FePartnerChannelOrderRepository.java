package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.entity.FePartnerChannelOrder;

import java.math.BigDecimal;
import java.util.List;

/**
 * 渠道订单仓储端口（契约 03 卷 §3.2 order / order/settle）。
 * 20261116-chenweihua：渠道订单只经下单/结清动作产生与流转，契约无台账 list 端点。
 */
public interface FePartnerChannelOrderRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerChannelOrder selectById(Long id);

    /** 查指定授权下指定结清状态的订单（只查未删除），供额度占用计算 */
    List<FePartnerChannelOrder> selectByAuthIdAndSettleStatus(Long authId, String settleStatus);

    /** 指定伙伴未结清（open）渠道订单金额合计（万元），无订单返回 0；credit/occupied 用 */
    BigDecimal sumOpenAmountByPartnerId(Long partnerId);

    /** 未删除订单总数（orderNo 流水号用） */
    long countAll();

    /** 新增，返回主键 */
    Long insert(FePartnerChannelOrder entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerChannelOrder entity);
}