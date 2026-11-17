package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerRebateSettlement;
import org.flowengine.partner.domain.query.FePartnerRebateSettlementQuery;

import java.util.Collection;
import java.util.List;

/**
 * 返利结算单仓储端口（契约 04 卷通用资源 rebateSettlement / 附录 A.38，owner 档）。
 * 20261116-chenweihua：owner/dept 范围由应用服务收敛到 query.ownerId/deptId 后传入。
 */
public interface FePartnerRebateSettlementRepository {

    /** 分页查（owner/dept 范围由应用服务收敛后传入过滤） */
    PageResult<FePartnerRebateSettlement> selectPage(int pageNum, int pageSize, FePartnerRebateSettlementQuery query);

    /** 按经销商名称精确查全部返利结算单（只查未删除，create_time DESC、id DESC），供渠道商工作台名称源下推；null/空白返回空列表 */
    List<FePartnerRebateSettlement> selectByDealer(String dealer);

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerRebateSettlement selectById(Long id);

    /** 新增，返回主键 */
    Long insert(FePartnerRebateSettlement entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerRebateSettlement entity);

    /** 批量逻辑删除，返回影响行数 */
    int deleteByIds(Collection<Long> ids);
}
