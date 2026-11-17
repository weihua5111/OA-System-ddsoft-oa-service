package org.flowengine.hr.application.attendance.service;

import org.flowengine.hr.application.attendance.cmd.HrAttRequestCmd;
import org.flowengine.hr.application.attendance.query.HrAttRequestQuery;
import org.flowengine.hr.domain.attendance.entity.HrAttRequest;
import org.flowengine.hr.domain.common.PageResult;

import java.util.List;

/**
 * 考勤单据应用服务接口（资源 attRequest）。
 * 20261117-chenweihua：create 走 requestModelError 模型校验 + requestHours 计算落 hours，状态置 draft；
 * submit/approve/effect 动作 T5 建；通用 update 仅 draft/rejected 可改（前端 use-request-drawer editable 口径），
 * 不碰 userId/审批字段/overtimeRate（生效以 dayKind 实时推导，T5）；契约 status 映射 approvalStatus 列。
 */
public interface HrAttRequestApplicationService {

    /** 分页列表（pageSize 上限 500） */
    PageResult<HrAttRequest> page(int pageNum, int pageSize, HrAttRequestQuery query);

    /** 详情，不存在抛「考勤单据不存在或已删除」 */
    HrAttRequest detail(Long id);

    /** 新增（模型校验+时长计算，状态 draft），返回主键 */
    Long create(HrAttRequestCmd cmd);

    /** 修改（乐观锁：revision 必带；重校模型并重算 hours） */
    void update(HrAttRequestCmd cmd);

    /** 批量逻辑删除 */
    void remove(List<Long> ids);
}
