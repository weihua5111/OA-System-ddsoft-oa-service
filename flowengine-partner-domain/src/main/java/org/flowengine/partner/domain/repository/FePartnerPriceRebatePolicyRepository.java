package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.entity.FePartnerPriceRebatePolicy;

/**
 * 返利政策仓储端口（契约 03 卷 §3.4 bind-policy 只读引用）。
 * 20261116-chenweihua：政策主数据由迁移种子维护（1930001–1930006），契约无政策 CRUD/list 端点，
 * 端口只暴露绑定校验所需的按主键读。
 */
public interface FePartnerPriceRebatePolicyRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerPriceRebatePolicy selectById(Long id);
}