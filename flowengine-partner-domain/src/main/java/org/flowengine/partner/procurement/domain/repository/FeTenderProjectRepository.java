package org.flowengine.partner.procurement.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.domain.entity.FeTenderProject;
import org.flowengine.partner.procurement.domain.query.FeTenderProjectQuery;

import java.util.Collection;
import java.util.List;

/**
 * 招标项目仓储端口（契约 06 卷 §6.5）。20261117-chenweihua：应用层只依赖本端口，实现见 infrastructure。
 * selectAll 供驾驶舱/漏斗/分类分布内存聚合（零裸 SQL）。
 */
public interface FeTenderProjectRepository {

    FeTenderProject selectById(Long id);

    PageResult<FeTenderProject> selectPage(int pageNum, int pageSize, FeTenderProjectQuery query);

    List<FeTenderProject> selectAll();

    List<FeTenderProject> selectByIds(Collection<Long> ids);

    int insert(FeTenderProject entity);

    int update(FeTenderProject entity);

    int deleteByIds(Collection<Long> ids);
}