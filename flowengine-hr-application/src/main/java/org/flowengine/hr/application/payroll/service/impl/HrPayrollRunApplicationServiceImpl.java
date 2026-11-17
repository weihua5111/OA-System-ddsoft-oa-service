package org.flowengine.hr.application.payroll.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.application.payroll.query.HrPayrollRunQuery;
import org.flowengine.hr.application.payroll.service.HrPayrollRunApplicationService;
import org.flowengine.hr.application.payroll.vo.HrPayrollRunVo;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.payroll.entity.HrPayrollRun;
import org.flowengine.hr.domain.payroll.repository.HrPayrollRunRepository;
import org.springframework.stereotype.Service;

/**
 * 薪酬核算单应用服务实现（只读）。
 * 20261117-chenweihua：写经 T5 核算服务（createRun 同月同 scope 幂等 FR-PAY-06、runPayroll 一键核算、
 * 状态机推进/发放登记均归 T5 专用端点原子写，run+明细复合事务留后端单事务服务）；
 * 本服务仅 page/detail，出参经 VO 显式回填 createBy/createTime（T2 报告 §7.1——实体公共列 @JsonIgnore，
 * 不回填前端列表创建人/时刻为空），paidTime/processInstanceId null→空串互映射（T1 COMMENT）。
 */
@Service("hrPayrollRunApplicationService")
@RequiredArgsConstructor
public class HrPayrollRunApplicationServiceImpl implements HrPayrollRunApplicationService {

    private final HrPayrollRunRepository payrollRunRepository;

    private static final String NOT_FOUND = "核算单不存在或已删除";

    @Override
    public PageResult<HrPayrollRunVo> page(int pageNum, int pageSize, HrPayrollRunQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrPayrollRun condition = new HrPayrollRun();
        if (query != null) {
            condition.setMonth(query.getMonth());
            condition.setStatus(query.getStatus());
            condition.setProcessInstanceId(query.getProcessInstanceId());
        }
        PageResult<HrPayrollRun> page = payrollRunRepository.selectPage(num, size, condition);
        return PageResult.of(page.getRows().stream().map(HrPayrollRunVo::from).toList(),
                page.getTotal(), page.getPageNum(), page.getPageSize());
    }

    @Override
    public HrPayrollRunVo detail(Long id) {
        if (id == null) {
            throw new ServiceException("核算单 id 不能为空");
        }
        HrPayrollRun exist = payrollRunRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return HrPayrollRunVo.from(exist);
    }
}
