package org.flowengine.hr.application.attendance.service;

import org.flowengine.hr.application.attendance.cmd.HrLeaveBalanceCmd;
import org.flowengine.hr.application.attendance.query.HrLeaveBalanceQuery;
import org.flowengine.hr.domain.attendance.entity.HrLeaveBalance;
import org.flowengine.hr.domain.common.PageResult;

import java.util.List;

/**
 * 假期余额应用服务接口（资源 leaveBalance）。
 * 20261117-chenweihua：员工×类型×年度唯一（DB 部分唯一索引 + 服务层前置中文提示）；
 * quota/used/frozen 调整必 append leaveBalanceLog（前后值/原因/操作人落 remark，简报留痕纪律）；
 * freeze/unfreeze 写路径 T5 建，本任务调整端点留痕即可；归属三元组创建后不可迁移。
 */
public interface HrLeaveBalanceApplicationService {

    /** 分页列表（pageSize 上限 500） */
    PageResult<HrLeaveBalance> page(int pageNum, int pageSize, HrLeaveBalanceQuery query);

    /** 详情，不存在抛「假期余额不存在或已删除」 */
    HrLeaveBalance detail(Long id);

    /** 新增（同人同类型同年重复拒绝；quota&gt;0 记 grant 流水），返回主键 */
    Long create(HrLeaveBalanceCmd cmd);

    /** 修改（乐观锁：revision 必带；quota/used/frozen 逐字段差额留痕） */
    void update(HrLeaveBalanceCmd cmd);

    /** 批量逻辑删除 */
    void remove(List<Long> ids);
}
