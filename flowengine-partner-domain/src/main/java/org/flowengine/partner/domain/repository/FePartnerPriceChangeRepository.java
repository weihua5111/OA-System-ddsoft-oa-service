package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.entity.FePartnerPriceChange;

import java.util.List;

/**
 * 价格变更申请仓储端口（契约 03 卷 §3.4 change / change/review / {id}/changes）。
 * 20261116-chenweihua：变更单只经动作产生与流转，无通用 CRUD。
 */
public interface FePartnerPriceChangeRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerPriceChange selectById(Long id);

    /** 查指定价盘的全部变更申请（只查未删除，applied_at DESC、id DESC） */
    List<FePartnerPriceChange> selectByPriceId(Long priceId);

    /** 指定价盘指定字段的待审批变更计数（同字段重复申请守卫） */
    long countPendingByPriceIdAndField(Long priceId, String field);

    /** 新增，返回主键 */
    Long insert(FePartnerPriceChange entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerPriceChange entity);
}