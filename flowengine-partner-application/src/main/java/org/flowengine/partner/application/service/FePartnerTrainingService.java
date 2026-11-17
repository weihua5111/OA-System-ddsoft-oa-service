package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerTrainingCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerTraining;
import org.flowengine.partner.domain.query.FePartnerTrainingQuery;

import java.util.List;

/**
 * 培训记录快照应用服务（契约 05 卷 §5.1 桥接 training / 附录 A.30，owner 档）。
 * 20261116-chenweihua：date 对外 yyyy-MM-dd 文本；列表与单条操作均做 scope 收敛。
 */
public interface FePartnerTrainingService {

    PageResult<FePartnerTraining> page(int pageNum, int pageSize, FePartnerTrainingQuery query);

    FePartnerTraining detail(Long id);

    Long create(PartnerTrainingCmd cmd);

    void update(PartnerTrainingCmd cmd);

    void remove(List<Long> ids);
}