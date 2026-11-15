package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerContactCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerContact;
import org.flowengine.partner.domain.query.FePartnerContactQuery;

import java.util.List;

/**
 * 伙伴联系人应用服务接口（契约 00 卷命名）。
 * 20261115-chenweihua：owner 档子资源，归属借父伙伴推导。
 */
public interface FePartnerContactService {

    /** 分页列表（按父伙伴归属收敛，pageSize 上限 500） */
    PageResult<FePartnerContact> page(int pageNum, int pageSize, FePartnerContactQuery query);

    /** 详情，不存在抛「联系人不存在或已删除」，父伙伴越权抛 403 */
    FePartnerContact detail(Long id);

    /** 新增，返回主键；父伙伴须存在且有权操作，isPrimary 服务端收敛 */
    Long create(PartnerContactCmd cmd);

    /** 修改（乐观锁：version 必带；partnerId 不可变更） */
    void update(PartnerContactCmd cmd);

    /** 批量逻辑删除（逐条校验父伙伴范围） */
    void remove(List<Long> ids);
}