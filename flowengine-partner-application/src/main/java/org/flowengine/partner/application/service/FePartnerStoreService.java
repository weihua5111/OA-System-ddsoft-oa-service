package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerStoreCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerStore;
import org.flowengine.partner.domain.query.FePartnerStoreQuery;

import java.util.List;

/**
 * 门店档案应用服务（契约 03 卷通用资源 store / 附录 A.47，owner 档）。
 * 20261116-chenweihua：桥接简化形状，通用 CRUD；与专项终端门店（channel/store）是两个资源。
 */
public interface FePartnerStoreService {

    PageResult<FePartnerStore> page(int pageNum, int pageSize, FePartnerStoreQuery query);

    FePartnerStore detail(Long id);

    Long create(PartnerStoreCmd cmd);

    void update(PartnerStoreCmd cmd);

    void remove(List<Long> ids);
}
