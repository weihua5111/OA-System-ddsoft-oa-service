package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPricePolicy;

import java.util.Collection;

/**
 * 价格政策仓储端口（契约 03 卷通用资源 pricePolicy / 附录 A.36，company 档）。
 * 20261116-chenweihua：价格政策跨分公司统一，无归属列、分页不做 scope 收敛。
 */
public interface FePartnerPricePolicyRepository {

    /** 分页（company 档，无归属收敛） */
    PageResult<FePartnerPricePolicy> page(Integer pageNum, Integer pageSize, String keyword,
                                          String sort, String orderDirection);

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerPricePolicy selectById(Long id);

    /** 新增，返回主键 */
    Long insert(FePartnerPricePolicy entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerPricePolicy entity);

    /** 批量逻辑删除，返回影响行数 */
    int deleteByIds(Collection<Long> ids);
}