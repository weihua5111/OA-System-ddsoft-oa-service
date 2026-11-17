package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerServiceTicket;

import java.util.Collection;
import java.util.List;

/**
 * 服务工单仓储端口（契约 05 卷 §5.4 专项族 service）。
 * 20261116-chenweihua：应用层只依赖本端口，实现见 infrastructure。
 * 契约 list 无筛选参数，selectPage 不带 query；无归属列，不做 owner 收敛。
 */
public interface FePartnerServiceTicketRepository {

    PageResult<FePartnerServiceTicket> selectPage(int pageNum, int pageSize);

    FePartnerServiceTicket selectById(Long id);

    Long insert(FePartnerServiceTicket entity);

    int update(FePartnerServiceTicket entity);

    int deleteByIds(Collection<Long> ids);

    /**
     * 全部未删除工单（不分页）——仅供知识库引用次数聚合（demo kbUsage 同口径：
     * 遍历全部工单的 kbIds），不用于 list 端点（list 一律走 selectPage 分页）。
     */
    List<FePartnerServiceTicket> selectAlive();
}