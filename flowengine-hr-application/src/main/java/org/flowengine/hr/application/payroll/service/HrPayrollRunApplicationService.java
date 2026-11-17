package org.flowengine.hr.application.payroll.service;

import org.flowengine.hr.application.payroll.query.HrPayrollRunQuery;
import org.flowengine.hr.application.payroll.vo.HrPayrollRunVo;
import org.flowengine.hr.domain.common.PageResult;

/**
 * 薪酬核算单应用服务接口（资源 payrollRun，只读）。
 * 20261117-chenweihua：写经 T5 核算服务（新建幂等 FR-PAY-06 同月同 scope 唯一有效 run、
 * 状态机 draft→calculated→approved→paid→archived 均归 T5 专用端点原子写）；
 * 出参经 VO 显式回填 createBy/createTime（T2 报告 §7.1），paidTime/processInstanceId null→空串互映射。
 */
public interface HrPayrollRunApplicationService {

    /** 分页列表（pageSize 上限 500；month/status 过滤） */
    PageResult<HrPayrollRunVo> page(int pageNum, int pageSize, HrPayrollRunQuery query);

    /** 详情，不存在抛「核算单不存在或已删除」 */
    HrPayrollRunVo detail(Long id);
}
