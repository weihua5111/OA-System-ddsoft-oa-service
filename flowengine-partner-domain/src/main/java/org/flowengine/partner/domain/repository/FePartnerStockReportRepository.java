package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerStockReport;

import java.util.Collection;
import java.util.List;

/**
 * 库存报表仓储端口（契约 03 卷通用资源 stockReport / 附录 A.40，owner 档）。
 * 20261116-chenweihua：桥接简化形状，通用 CRUD。
 */
public interface FePartnerStockReportRepository {

    /** 分页（owner/dept 范围由应用服务收敛后传入过滤） */
    PageResult<FePartnerStockReport> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                          String keyword, String period, String sort, String orderDirection);

    /** 按经销商名称精确查全部库存报表（只查未删除，create_time DESC、id DESC），供渠道商工作台名称源下推；null/空白返回空列表 */
    List<FePartnerStockReport> selectByDealer(String dealer);

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerStockReport selectById(Long id);

    /** 新增，返回主键 */
    Long insert(FePartnerStockReport entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerStockReport entity);

    /** 批量逻辑删除，返回影响行数 */
    int deleteByIds(Collection<Long> ids);
}