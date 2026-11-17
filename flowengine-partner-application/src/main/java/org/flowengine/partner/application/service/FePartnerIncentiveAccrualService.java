package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerIncentiveAccrualCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerIncentiveAccrual;
import org.flowengine.partner.domain.query.FePartnerIncentiveAccrualQuery;

import java.util.List;

/**
 * 激励计提台账应用服务（契约 04 卷专项族 incentive / 附录 A.51，owner 档）。
 * 20261116-chenweihua：通用 CRUD 为运维修正口径；计提生成/确认/兑现走
 * {@link FePartnerIncentiveService} 专项动作。列表与单条操作均做 scope 收敛。
 */
public interface FePartnerIncentiveAccrualService {

    PageResult<FePartnerIncentiveAccrual> page(int pageNum, int pageSize, FePartnerIncentiveAccrualQuery query);

    FePartnerIncentiveAccrual detail(Long id);

    Long create(PartnerIncentiveAccrualCmd cmd);

    void update(PartnerIncentiveAccrualCmd cmd);

    void remove(List<Long> ids);
}