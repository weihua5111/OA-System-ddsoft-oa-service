package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerChangeLogCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerChangeLog;
import org.flowengine.partner.domain.query.FePartnerChangeLogQuery;

/**
 * 伙伴变更流水应用服务接口（契约 00 卷命名）。
 * 20261115-chenweihua：owner 档子资源，归属借父伙伴推导。
 * <b>只写不改</b>（契约 01 卷 §1.6）：刻意不提供 update / remove 方法。
 */
public interface FePartnerChangeLogService {

    /** 分页列表（按父伙伴归属收敛，pageSize 上限 500） */
    PageResult<FePartnerChangeLog> page(int pageNum, int pageSize, FePartnerChangeLogQuery query);

    /** 详情，不存在抛「变更流水不存在或已删除」，父伙伴越权抛 403 */
    FePartnerChangeLog detail(Long id);

    /** 新增流水，返回主键；父伙伴须存在且有权操作 */
    Long create(PartnerChangeLogCmd cmd);
}