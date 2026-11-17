package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPerformance;
import org.flowengine.partner.domain.query.FePartnerPerformanceQuery;

import java.util.Collection;

/**
 * 绩效快照仓储端口（契约 05 卷 §5.1 桥接 performance / 附录 A.31，owner 档）。
 * 20261116-chenweihua：owner/dept 范围由应用服务收敛到 query.ownerId/deptId 后传入。
 */
public interface FePartnerPerformanceRepository {

    /** 分页查（owner/dept 范围由应用服务收敛后传入过滤） */
    PageResult<FePartnerPerformance> selectPage(int pageNum, int pageSize, FePartnerPerformanceQuery query);

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerPerformance selectById(Long id);

    /** 新增，返回主键 */
    Long insert(FePartnerPerformance entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerPerformance entity);

    /** 批量逻辑删除，返回影响行数 */
    int deleteByIds(Collection<Long> ids);
}