package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerPerformanceCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPerformance;
import org.flowengine.partner.domain.query.FePartnerPerformanceQuery;

import java.util.List;

/**
 * 绩效快照应用服务（契约 05 卷 §5.1 桥接 performance / 附录 A.31，owner 档）。
 * 20261116-chenweihua：supplier 为供应商名称文本；列表与单条操作均做 scope 收敛。
 */
public interface FePartnerPerformanceService {

    PageResult<FePartnerPerformance> page(int pageNum, int pageSize, FePartnerPerformanceQuery query);

    FePartnerPerformance detail(Long id);

    Long create(PartnerPerformanceCmd cmd);

    void update(PartnerPerformanceCmd cmd);

    void remove(List<Long> ids);
}