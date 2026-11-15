package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerReconciliationCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerReconciliation;
import org.flowengine.partner.domain.query.FePartnerReconciliationQuery;

import java.util.List;

/**
 * 对账单应用服务（契约 02 卷 §2.1 通用资源 reconciliation / 附录 A.24）。
 *
 * <p>srm/portal.vue 通用实体工作区消费的独立 owner 档。工作流流转（recWf）
 * 由前端 PUT 改 status，后端只做枚举合法性校验，不做状态机守卫（demo 无守卫）。</p>
 *
 * @author flowengine
 */
public interface FePartnerReconciliationService {

    /** 分页列表（owner 档 scope=mine/dept/all，pageSize 上限 500） */
    PageResult<FePartnerReconciliation> page(int pageNum, int pageSize, FePartnerReconciliationQuery query);

    /** 详情，不存在抛「对账单不存在或已删除」 */
    FePartnerReconciliation detail(Long id);

    /** 新增，返回主键；recNo 缺省系统生成，指定则查重 */
    Long create(PartnerReconciliationCmd cmd);

    /** 修改（乐观锁：version 必带，冲突报固定文案；null 字段不改） */
    void update(PartnerReconciliationCmd cmd);

    /** 批量逻辑删除 */
    void remove(List<Long> ids);
}