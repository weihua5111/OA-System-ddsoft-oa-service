package org.flowengine.hr.application.core.service;

import org.flowengine.hr.application.core.cmd.HrSalaryHistoryCmd;
import org.flowengine.hr.application.core.query.HrSalaryHistoryQuery;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrSalaryHistory;

import java.util.List;

/**
 * 薪资沿革应用服务接口（hr_salary_history 只增不改不删，仅 create+page+按员工列表）。
 * 20261117-chenweihua：掩码责任裁决（B0-T7 闭环 T5 Minor）——薪资可见性以 hr:payroll:salary:view
 * 权限门控为边界，持码者明文（企业正确行为）；前端展示掩码仅演示态模拟，后端不做展示侧掩码。
 * 留痕（hr_change_log）前后值仍在写入侧掩码（HrMasks.salary，R49），与本裁决不冲突。
 */
public interface HrSalaryHistoryApplicationService {

    /** 分页列表（pageSize 上限 500） */
    PageResult<HrSalaryHistory> page(int pageNum, int pageSize, HrSalaryHistoryQuery query);

    /** 追加一条薪资沿革，返回主键 */
    Long create(HrSalaryHistoryCmd cmd);

    /** 员工全部薪资沿革（档案页签，按生效日期升序） */
    List<HrSalaryHistory> listByUserId(Long userId);
}