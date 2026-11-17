package org.flowengine.partner.procurement.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.domain.entity.FeTenderNotice;
import org.flowengine.partner.procurement.domain.query.FeTenderNoticeQuery;

import java.util.Collection;
import java.util.List;

/**
 * 公告仓储端口（契约 06 卷 §6.5/§6.6）。20261117-chenweihua：对外公开公告经 query(status=published,scope=public) 裁剪。
 */
public interface FeTenderNoticeRepository {

    FeTenderNotice selectById(Long id);

    PageResult<FeTenderNotice> selectPage(int pageNum, int pageSize, FeTenderNoticeQuery query);

    List<FeTenderNotice> selectAll();

    List<FeTenderNotice> selectByIds(Collection<Long> ids);

    List<FeTenderNotice> selectByLotId(Long lotId);

    List<FeTenderNotice> selectByProjectId(Long projectId);

    int insert(FeTenderNotice entity);

    int update(FeTenderNotice entity);

    int deleteByIds(Collection<Long> ids);
}