package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerJointOpportunity;
import org.flowengine.partner.domain.query.FePartnerJointOpportunityQuery;

import java.util.Collection;

/**
 * 联合商机快照仓储端口（契约 05 卷 §5.1 桥接 jointOpp / 附录 A.48，owner 档）。
 * 20261116-chenweihua：owner/dept 范围由应用服务收敛到 query.ownerId/deptId 后传入。
 */
public interface FePartnerJointOpportunityRepository {

    /** 分页查（owner/dept 范围由应用服务收敛后传入过滤） */
    PageResult<FePartnerJointOpportunity> selectPage(int pageNum, int pageSize, FePartnerJointOpportunityQuery query);

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerJointOpportunity selectById(Long id);

    /** 新增，返回主键 */
    Long insert(FePartnerJointOpportunity entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerJointOpportunity entity);

    /** 批量逻辑删除，返回影响行数 */
    int deleteByIds(Collection<Long> ids);
}