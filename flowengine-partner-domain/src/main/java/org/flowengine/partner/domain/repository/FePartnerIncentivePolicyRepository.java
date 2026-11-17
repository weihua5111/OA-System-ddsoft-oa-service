package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerIncentivePolicy;
import org.flowengine.partner.domain.query.FePartnerIncentivePolicyQuery;

import java.util.Collection;
import java.util.List;

/**
 * 激励政策仓储端口（契约 04 卷通用资源 incentivePolicy / 附录 A.49，company 档）。
 * 20261116-chenweihua：公司档无归属收敛；selectByIds 供成本 byType 归集（缺失/已软删跳过）。
 */
public interface FePartnerIncentivePolicyRepository {

    /** 分页查（公司档，无归属过滤） */
    PageResult<FePartnerIncentivePolicy> selectPage(int pageNum, int pageSize, FePartnerIncentivePolicyQuery query);

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerIncentivePolicy selectById(Long id);

    /** 批量按主键查（只查未删除），供成本 byType 归集 */
    List<FePartnerIncentivePolicy> selectByIds(Collection<Long> ids);

    /** 新增，返回主键 */
    Long insert(FePartnerIncentivePolicy entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerIncentivePolicy entity);

    /** 批量逻辑删除，返回影响行数（计提记录保留） */
    int deleteByIds(Collection<Long> ids);
}
