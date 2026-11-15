package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerRequisitionCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerRequisition;
import org.flowengine.partner.domain.query.FePartnerRequisitionQuery;

import java.util.List;

/**
 * 请购单应用服务（契约 02 卷 §2.1 通用资源 requisition / 附录 A.27）。
 *
 * <p>srm.vue 通用实体工作区消费的独立 owner 档。工作流流转（reqWf：draft→approved→sourced）
 * 由前端 PUT 改 status，后端只做枚举合法性校验，不做状态机守卫（demo 无守卫）。</p>
 *
 * @author flowengine
 */
public interface FePartnerRequisitionService {

    /** 分页列表（owner 档 scope=mine/dept/all，pageSize 上限 500） */
    PageResult<FePartnerRequisition> page(int pageNum, int pageSize, FePartnerRequisitionQuery query);

    /** 详情，不存在抛「请购单不存在或已删除」 */
    FePartnerRequisition detail(Long id);

    /** 新增，返回主键；必填 dept/material/qty/budget/needDate，reqNo 缺省系统生成 */
    Long create(PartnerRequisitionCmd cmd);

    /** 修改（乐观锁：version 必带，冲突报固定文案；null 字段不改） */
    void update(PartnerRequisitionCmd cmd);

    /** 批量逻辑删除 */
    void remove(List<Long> ids);
}