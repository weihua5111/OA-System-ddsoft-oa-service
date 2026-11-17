package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerOpportunity;
import org.flowengine.partner.domain.query.FePartnerOpportunityQuery;

import java.util.Collection;

/**
 * 专项商机仓储端口（契约 05 卷 §5.2 opportunity 族 / 附录 A.100.9，owner 档）。
 * 20261116-chenweihua：owner/dept 范围由应用服务收敛到 query.ownerId/deptId 后传入。
 */
public interface FePartnerOpportunityRepository {

    /** 分页查（owner/dept 范围由应用服务收敛后传入过滤） */
    PageResult<FePartnerOpportunity> selectPage(int pageNum, int pageSize, FePartnerOpportunityQuery query);

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerOpportunity selectById(Long id);

    /** 新增，返回主键 */
    Long insert(FePartnerOpportunity entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerOpportunity entity);

    /** 批量逻辑删除，返回影响行数 */
    int deleteByIds(Collection<Long> ids);
}