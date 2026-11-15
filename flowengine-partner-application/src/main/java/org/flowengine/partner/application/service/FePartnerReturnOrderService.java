package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerReturnOrderCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerReturnOrder;
import org.flowengine.partner.domain.query.FePartnerReturnOrderQuery;

import java.util.List;

/**
 * 采购退货单应用服务（契约 02 卷 §2.1 通用资源 returnOrder / 附录 A.28）。
 *
 * <p>srm.vue 通用实体工作区消费的独立 owner 档。工作流流转（retWf：apply→approved→refunded）
 * 由前端 PUT 改 status，后端只做枚举合法性校验，不做状态机守卫（demo 无守卫）。</p>
 *
 * @author flowengine
 */
public interface FePartnerReturnOrderService {

    /** 分页列表（owner 档 scope=mine/dept/all，pageSize 上限 500） */
    PageResult<FePartnerReturnOrder> page(int pageNum, int pageSize, FePartnerReturnOrderQuery query);

    /** 详情，不存在抛「退货单不存在或已删除」 */
    FePartnerReturnOrder detail(Long id);

    /** 新增，返回主键；retNo 缺省系统生成，指定则查重 */
    Long create(PartnerReturnOrderCmd cmd);

    /** 修改（乐观锁：version 必带，冲突报固定文案；null 字段不改） */
    void update(PartnerReturnOrderCmd cmd);

    /** 批量逻辑删除 */
    void remove(List<Long> ids);
}