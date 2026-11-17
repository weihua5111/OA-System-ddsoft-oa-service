package org.flowengine.partner.procurement.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.domain.entity.FeTenderDocument;
import org.flowengine.partner.procurement.domain.query.FeTenderDocumentQuery;

import java.util.Collection;
import java.util.List;

/**
 * 制度文件仓储端口（契约 06 卷 §6.8）。20261117-chenweihua：首页法律法规栏与制度页共用一份。
 */
public interface FeTenderDocumentRepository {

    FeTenderDocument selectById(Long id);

    PageResult<FeTenderDocument> selectPage(int pageNum, int pageSize, FeTenderDocumentQuery query);

    List<FeTenderDocument> selectAll();

    int insert(FeTenderDocument entity);

    int update(FeTenderDocument entity);

    int deleteByIds(Collection<Long> ids);
}