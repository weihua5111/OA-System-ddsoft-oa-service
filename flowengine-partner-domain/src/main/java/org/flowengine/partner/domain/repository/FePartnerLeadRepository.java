package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerLead;
import org.flowengine.partner.domain.query.FePartnerLeadQuery;

import java.util.Collection;

/**
 * 线索仓储端口（契约 05 卷 §5.2 opportunity 族 / 附录 A.100.9，owner 档）。
 * 20261116-chenweihua：owner/dept 范围由应用服务收敛到 query.ownerId/deptId 后传入。
 */
public interface FePartnerLeadRepository {

    /** 分页查（owner/dept 范围由应用服务收敛后传入过滤） */
    PageResult<FePartnerLead> selectPage(int pageNum, int pageSize, FePartnerLeadQuery query);

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerLead selectById(Long id);

    /** 新增，返回主键 */
    Long insert(FePartnerLead entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerLead entity);

    /** 批量逻辑删除，返回影响行数 */
    int deleteByIds(Collection<Long> ids);
}