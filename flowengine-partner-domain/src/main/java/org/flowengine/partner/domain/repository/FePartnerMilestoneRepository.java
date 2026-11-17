package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerMilestone;

import java.util.Collection;

/**
 * 商机里程碑仓储端口（契约 05 卷 §5.2 opportunity 族子资源 / 附录 A.100.9）。
 * 20261116-chenweihua：归属借父商机推导，表无 owner_id/dept_id 列；契约未定义 list 端点。
 */
public interface FePartnerMilestoneRepository {

    /** 分页查（默认序，契约未定义里程碑列表端点） */
    PageResult<FePartnerMilestone> selectPage(int pageNum, int pageSize);

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerMilestone selectById(Long id);

    /** 新增，返回主键 */
    Long insert(FePartnerMilestone entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerMilestone entity);

    /** 批量逻辑删除，返回影响行数 */
    int deleteByIds(Collection<Long> ids);
}