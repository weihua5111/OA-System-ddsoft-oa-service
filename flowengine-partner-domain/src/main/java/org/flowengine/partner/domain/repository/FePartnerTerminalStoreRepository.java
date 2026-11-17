package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerTerminalStore;
import org.flowengine.partner.domain.query.FePartnerTerminalStoreQuery;

import java.util.List;

/**
 * 终端门店仓储端口（契约 03 卷 §3.3 store/list + expand/close/reopen）。
 * 20261116-chenweihua：契约无门店 create/update/delete 端点，门店主数据由运维导入；
 * 端口只暴露动作所需的读与整行更新。父伙伴 owner 档子资源。
 */
public interface FePartnerTerminalStoreRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerTerminalStore selectById(Long id);

    /**
     * 分页查。
     *
     * @param scopePartnerIds 可访问伙伴 id 集合：null 表示不收敛（超管 all），
     *                        非空列表表示 partner_id IN (集合)；调用方保证非 null 时必非空
     */
    PageResult<FePartnerTerminalStore> selectPage(int pageNum, int pageSize, FePartnerTerminalStoreQuery query,
                                                  List<Long> scopePartnerIds);

    /** 查指定伙伴的全部门店（只查未删除，create_time DESC、id DESC） */
    List<FePartnerTerminalStore> selectByPartnerId(Long partnerId);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerTerminalStore entity);
}