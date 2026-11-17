package org.flowengine.hr.application.core.service;

import org.flowengine.hr.application.core.cmd.HrReminderCmd;
import org.flowengine.hr.application.core.query.HrReminderQuery;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrReminder;

import java.util.List;

/**
 * 提醒应用服务接口（资源 reminder）。
 * 20261117-chenweihua：自动生成（生日/合同到期等扫描）属 T6；B0 提供 CRUD 与 handled 标记。
 */
public interface HrReminderApplicationService {

    /** 分页列表（pageSize 上限 500） */
    PageResult<HrReminder> page(int pageNum, int pageSize, HrReminderQuery query);

    /** 详情，不存在抛「提醒不存在或已删除」 */
    HrReminder detail(Long id);

    /** 新增，返回主键 */
    Long create(HrReminderCmd cmd);

    /** 修改（不碰 kind/userId；乐观锁：revision 必带） */
    void update(HrReminderCmd cmd);

    /** 批量逻辑删除 */
    void remove(List<Long> ids);
}