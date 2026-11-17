package org.flowengine.hr.application.core.service;

import org.flowengine.hr.application.core.cmd.HrSalaryHistoryCmd;
import org.flowengine.hr.application.core.query.HrSalaryHistoryQuery;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrSalaryHistory;

import java.util.List;

/**
 * 薪资沿革应用服务接口（hr_salary_history 只增不改不删，仅 create+page+按员工列表）。
 * 20261117-chenweihua：薪资敏感字段，展示侧掩码由 Controller/权限层负责（B0-T5）。
 */
public interface HrSalaryHistoryApplicationService {

    /** 分页列表（pageSize 上限 500） */
    PageResult<HrSalaryHistory> page(int pageNum, int pageSize, HrSalaryHistoryQuery query);

    /** 追加一条薪资沿革，返回主键 */
    Long create(HrSalaryHistoryCmd cmd);

    /** 员工全部薪资沿革（档案页签，按生效日期升序） */
    List<HrSalaryHistory> listByUserId(Long userId);
}