package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerJointSolution;

import java.util.Collection;

/**
 * 联合方案仓储端口（契约 05 卷 §5.2 opportunity 族 / 附录 A.100.9，owner 档）。
 * 20261116-chenweihua：契约未定义方案 list 端点，selectPage 仅留标准分页形状（无查询条件）。
 */
public interface FePartnerJointSolutionRepository {

    /** 分页查（默认序，契约未定义方案列表过滤条件） */
    PageResult<FePartnerJointSolution> selectPage(int pageNum, int pageSize);

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerJointSolution selectById(Long id);

    /** 新增，返回主键 */
    Long insert(FePartnerJointSolution entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerJointSolution entity);

    /** 批量逻辑删除，返回影响行数 */
    int deleteByIds(Collection<Long> ids);
}