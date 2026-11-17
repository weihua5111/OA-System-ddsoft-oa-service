package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPriceProtection;
import org.flowengine.partner.domain.query.FePartnerPriceProtectionQuery;

import java.util.Collection;
import java.util.List;

/**
 * 价格保护申请仓储端口（契约 04 卷通用资源 priceProtection / 附录 A.52，owner 档）。
 * 20261116-chenweihua：列表 owner 收敛；成本聚合 selectAll 为公司全量（不收敛）。
 */
public interface FePartnerPriceProtectionRepository {

    /** 分页查（owner/dept 范围由应用服务收敛后传入过滤） */
    PageResult<FePartnerPriceProtection> selectPage(int pageNum, int pageSize, FePartnerPriceProtectionQuery query);

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerPriceProtection selectById(Long id);

    /** 全部未删除申请（成本聚合用，公司全量） */
    List<FePartnerPriceProtection> selectAll();

    /** 新增，返回主键 */
    Long insert(FePartnerPriceProtection entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerPriceProtection entity);

    /** 批量逻辑删除，返回影响行数 */
    int deleteByIds(Collection<Long> ids);
}
