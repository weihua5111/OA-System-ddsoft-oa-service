package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerRelationCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerRelation;
import org.flowengine.partner.domain.query.FePartnerRelationQuery;

import java.util.List;

/**
 * 伙伴间关系应用服务接口（契约 00 卷命名）。
 * 20261115-chenweihua：owner 档子资源，归属借父伙伴推导。
 */
public interface FePartnerRelationService {

    /** 分页列表（按父伙伴归属收敛，pageSize 上限 500） */
    PageResult<FePartnerRelation> page(int pageNum, int pageSize, FePartnerRelationQuery query);

    /** 详情，不存在抛「关联关系不存在或已删除」，父伙伴越权抛 403 */
    FePartnerRelation detail(Long id);

    /** 新增，返回主键；父伙伴须存在且有权操作 */
    Long create(PartnerRelationCmd cmd);

    /** 修改（乐观锁：version 必带；partnerId 不可变更） */
    void update(PartnerRelationCmd cmd);

    /** 批量逻辑删除（逐条校验父伙伴范围） */
    void remove(List<Long> ids);
}