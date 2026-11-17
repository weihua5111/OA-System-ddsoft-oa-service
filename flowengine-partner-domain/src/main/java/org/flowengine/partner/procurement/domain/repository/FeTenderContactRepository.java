package org.flowengine.partner.procurement.domain.repository;

import org.flowengine.partner.procurement.domain.entity.FeTenderContact;

/**
 * 门户联系信息仓储端口（契约 06 卷 §6.8）。20261117-chenweihua：单行配置，selectFirst 取首行。
 */
public interface FeTenderContactRepository {

    FeTenderContact selectFirst();

    int insert(FeTenderContact entity);

    int update(FeTenderContact entity);
}