package org.flowengine.partner.procurement.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.domain.entity.FeTenderLot;
import org.flowengine.partner.procurement.domain.query.FeTenderLotQuery;

import java.util.Collection;
import java.util.List;

/**
 * 标段仓储端口（契约 06 卷 §6.5）。20261117-chenweihua：selectByProjectId(s) 供项目详情聚合 lotIds。
 */
public interface FeTenderLotRepository {

    FeTenderLot selectById(Long id);

    PageResult<FeTenderLot> selectPage(int pageNum, int pageSize, FeTenderLotQuery query);

    List<FeTenderLot> selectAll();

    List<FeTenderLot> selectByIds(Collection<Long> ids);

    List<FeTenderLot> selectByProjectId(Long projectId);

    List<FeTenderLot> selectByProjectIds(Collection<Long> projectIds);

    int insert(FeTenderLot entity);

    int update(FeTenderLot entity);

    int deleteByIds(Collection<Long> ids);
}