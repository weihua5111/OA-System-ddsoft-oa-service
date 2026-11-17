package org.flowengine.hr.application.payroll.service;

import org.flowengine.hr.application.payroll.query.HrPayrollDetailQuery;
import org.flowengine.hr.application.payroll.vo.HrPayrollDetailVo;
import org.flowengine.hr.domain.common.PageResult;

import java.util.List;

/**
 * 薪酬核算明细应用服务接口（资源 payrollDetail，只读）。
 * 20261117-chenweihua：写经 T5 核算服务（逐人明细产出/重算原位替换/签收登记均归 T5 专用端点）；
 * 工资条本人查询 listByUserMonth 服务方法预留（T5 端点消费，仓储 selectByUserMonth 两步查询承接，
 * hr:pay:payslip 本人强制越权防护归 T4 权限层）；receiptTime null→空串互映射（T1 COMMENT）。
 */
public interface HrPayrollDetailApplicationService {

    /** 分页列表（pageSize 上限 500；runId/userId/receipt 过滤） */
    PageResult<HrPayrollDetailVo> page(int pageNum, int pageSize, HrPayrollDetailQuery query);

    /** 详情，不存在抛「核算明细不存在或已删除」 */
    HrPayrollDetailVo detail(Long id);

    /** 工资条本人查询：员工指定核算月份全部明细（run_id 倒序 + id 升序；任一参数空白/null 返回空列表） */
    List<HrPayrollDetailVo> listByUserMonth(Long userId, String month);
}
