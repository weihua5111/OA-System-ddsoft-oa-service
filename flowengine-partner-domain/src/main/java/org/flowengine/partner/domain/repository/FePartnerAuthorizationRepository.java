package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerAuthorization;
import org.flowengine.partner.domain.query.FePartnerAuthorizationQuery;

import java.util.List;

/**
 * 经销授权仓储端口（契约 03 卷 §3.2，专项族承接通用 CRUD）。
 * 20261116-chenweihua：父伙伴 owner 档子资源，列表收敛由应用层算出可访问伙伴 id 集合后传入。
 */
public interface FePartnerAuthorizationRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerAuthorization selectById(Long id);

    /**
     * 分页查。
     *
     * @param scopePartnerIds 可访问伙伴 id 集合：null 表示不收敛（超管 all），
     *                        非空列表表示 partner_id IN (集合)；调用方保证非 null 时必非空
     */
    PageResult<FePartnerAuthorization> selectPage(int pageNum, int pageSize, FePartnerAuthorizationQuery query,
                                                  List<Long> scopePartnerIds);

    /** 新增，返回主键 */
    Long insert(FePartnerAuthorization entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerAuthorization entity);

    /** 批量逻辑删除，返回影响行数 */
    int deleteByIds(List<Long> ids);

    /** 查指定伙伴的全部授权（只查未删除，create_time DESC、id DESC），供重叠查重与下单匹配 */
    List<FePartnerAuthorization> selectByPartnerId(Long partnerId);

    /**
     * 按伙伴 id 集合批量查（health 用）。
     * null 表示不收敛（查全部未删除）；空列表返回空结果，调用方不得传空给未守卫实现。
     */
    List<FePartnerAuthorization> selectByPartnerIds(List<Long> partnerIds);

    /** 未删除授权总数（authNo 流水号用） */
    long countAll();
}