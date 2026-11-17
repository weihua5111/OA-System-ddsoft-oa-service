package org.flowengine.partner.procurement.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.domain.entity.FeTenderHelp;
import org.flowengine.partner.procurement.domain.query.FeTenderHelpQuery;

import java.util.Collection;
import java.util.List;

/**
 * 帮助中心仓储端口（契约 06 卷 §6.8）。
 */
public interface FeTenderHelpRepository {

    FeTenderHelp selectById(Long id);

    PageResult<FeTenderHelp> selectPage(int pageNum, int pageSize, FeTenderHelpQuery query);

    List<FeTenderHelp> selectAll();

    int insert(FeTenderHelp entity);

    int update(FeTenderHelp entity);

    int deleteByIds(Collection<Long> ids);
}