package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerMdfApplyCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerMdfApply;
import org.flowengine.partner.domain.query.FePartnerMdfApplyQuery;

import java.util.List;

/**
 * MDF 市场基金申请应用服务（契约 04 卷通用资源 mdf / 附录 A.39，owner 档）。
 * 20261116-chenweihua：实体 FePartnerMdfApply；列表与单条操作均做 scope 收敛。
 */
public interface FePartnerMdfApplyService {

    PageResult<FePartnerMdfApply> page(int pageNum, int pageSize, FePartnerMdfApplyQuery query);

    FePartnerMdfApply detail(Long id);

    Long create(PartnerMdfApplyCmd cmd);

    void update(PartnerMdfApplyCmd cmd);

    void remove(List<Long> ids);
}