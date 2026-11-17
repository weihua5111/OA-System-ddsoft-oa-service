package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerCertificationCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerCertification;
import org.flowengine.partner.domain.query.FePartnerCertificationQuery;

import java.util.List;

/**
 * 认证快照应用服务（契约 05 卷 §5.1 桥接 certification / 附录 A.43，owner 档）。
 * 20261116-chenweihua：level 为认证等级自由文本；列表与单条操作均做 scope 收敛。
 */
public interface FePartnerCertificationService {

    PageResult<FePartnerCertification> page(int pageNum, int pageSize, FePartnerCertificationQuery query);

    FePartnerCertification detail(Long id);

    Long create(PartnerCertificationCmd cmd);

    void update(PartnerCertificationCmd cmd);

    void remove(List<Long> ids);
}