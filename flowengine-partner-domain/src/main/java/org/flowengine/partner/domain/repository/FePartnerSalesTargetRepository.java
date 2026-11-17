package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerSalesTarget;

import java.util.Collection;
import java.util.List;

/**
 * 销售目标仓储端口（契约 03 卷通用资源 target / 附录 A.34，owner 档）。
 * 20261116-chenweihua：achievement 达成率按 partner_id+period 过滤后 sum(achieved)/sum(target)。
 */
public interface FePartnerSalesTargetRepository {

    /** 分页（owner/dept 范围由应用服务收敛后传入过滤） */
    PageResult<FePartnerSalesTarget> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                          String keyword, String period, Long partnerId,
                                          String sort, String orderDirection);

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerSalesTarget selectById(Long id);

    /** 按伙伴+期间查全部目标行（只查未删除），achievement 统计用 */
    List<FePartnerSalesTarget> selectByPartnerIdAndPeriod(Long partnerId, String period);

    /** 新增，返回主键 */
    Long insert(FePartnerSalesTarget entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerSalesTarget entity);

    /** 批量逻辑删除，返回影响行数 */
    int deleteByIds(Collection<Long> ids);
}