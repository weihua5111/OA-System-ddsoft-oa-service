package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerRebatePolicy;
import org.flowengine.partner.domain.query.FePartnerRebatePolicyQuery;

import java.util.Collection;

/**
 * 返利政策仓储端口（契约 04 卷通用资源 rebatePolicy / 附录 A.37，company 档）。
 * 20261116-chenweihua：公司档无归属收敛，通用 CRUD。
 */
public interface FePartnerRebatePolicyRepository {

    /** 分页查（公司档，无归属过滤） */
    PageResult<FePartnerRebatePolicy> selectPage(int pageNum, int pageSize, FePartnerRebatePolicyQuery query);

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerRebatePolicy selectById(Long id);

    /** 新增，返回主键 */
    Long insert(FePartnerRebatePolicy entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerRebatePolicy entity);

    /** 批量逻辑删除，返回影响行数 */
    int deleteByIds(Collection<Long> ids);
}
