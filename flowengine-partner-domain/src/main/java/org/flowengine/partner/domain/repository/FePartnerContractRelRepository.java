package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerContractRel;
import org.flowengine.partner.domain.query.FePartnerContractRelQuery;

import java.util.List;

/**
 * 伙伴合同/客户关联仓储端口（契约 00 卷分层纪律）。
 * 20261115-chenweihua：owner 档子资源，列表收敛由应用层算出可访问伙伴 id 集合后传入。
 */
public interface FePartnerContractRelRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerContractRel selectById(Long id);

    /**
     * 分页查。
     *
     * @param scopePartnerIds 可访问伙伴 id 集合：null 表示不收敛（超管 all），
     *                        非空列表表示 partner_id IN (集合)；调用方保证非 null 时必非空
     */
    PageResult<FePartnerContractRel> selectPage(int pageNum, int pageSize, FePartnerContractRelQuery query,
                                                List<Long> scopePartnerIds);

    /** 新增，返回主键 */
    Long insert(FePartnerContractRel entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerContractRel entity);

    /** 批量逻辑删除，返回影响行数 */
    int deleteByIds(List<Long> ids);

    /** 查指定伙伴的全部合同/客户关联（只查未删除，按创建时间序），供 360 聚合（contractType 区分） */
    List<FePartnerContractRel> selectByPartnerId(Long partnerId);

    /**
     * 合并转移：把 fromPartner 的全部未删除关联改挂到 toPartner（merge 策略副作用）。
     * 系统级批量改挂，不走逐行乐观锁；返回影响行数。
     */
    int reassignPartnerId(Long fromPartnerId, Long toPartnerId);
}
