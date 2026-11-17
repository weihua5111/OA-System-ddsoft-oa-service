package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerQuota;
import org.flowengine.partner.domain.query.FePartnerQuotaQuery;

import java.util.Collection;
import java.util.List;

/**
 * 提货配额仓储端口（契约 04 卷专项 X2 / 附录 A.58，company 档）。
 * 20261116-chenweihua：公司档无归属收敛；双闸授信联动需按伙伴聚合全部生效配额。
 */
public interface FePartnerQuotaRepository {

    /** 分页查（公司档，无归属过滤） */
    PageResult<FePartnerQuota> selectPage(int pageNum, int pageSize, FePartnerQuotaQuery query);

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerQuota selectById(Long id);

    /** 全部未删除配额（metrics/issues 用，公司全量） */
    List<FePartnerQuota> selectAll();

    /** 按伙伴查全部未删除配额（授信占用合计用） */
    List<FePartnerQuota> selectByPartnerId(Long partnerId);

    /** 未删除配额总数（quotaNo 自动编号用） */
    long countAll();

    /** 按编号计数（未删除，编号唯一守卫用） */
    long countByQuotaNo(String quotaNo);

    /** 按四维计数（未删除，伙伴+区域+产品线+期间查重守卫用） */
    long countByDim(Long partnerId, String region, String line, String period);

    /** 新增，返回主键 */
    Long insert(FePartnerQuota entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerQuota entity);

    /** 批量逻辑删除，返回影响行数 */
    int deleteByIds(Collection<Long> ids);
}
