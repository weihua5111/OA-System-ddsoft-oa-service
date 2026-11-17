package org.flowengine.hr.application.payroll.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.application.payroll.query.HrPayrollDetailQuery;
import org.flowengine.hr.application.payroll.service.HrPayrollDetailApplicationService;
import org.flowengine.hr.application.payroll.vo.HrPayrollDetailVo;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.payroll.entity.HrPayrollDetail;
import org.flowengine.hr.domain.payroll.repository.HrPayrollDetailRepository;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 薪酬核算明细应用服务实现（只读）。
 * 20261117-chenweihua：写经 T5 核算服务（逐人明细产出/重算原位替换/签收登记均归 T5 专用端点，
 * 前端不双写派生数据 refreshMonthly 先例）；本服务仅 page/detail + listByUserMonth 工资条本人查询预留
 * （T5 端点消费，仓储 selectByUserMonth 两步查询：month→未删除 runIds→IN 过滤，两步均 del_flag='0'）。
 * receiptTime null→空串互映射（T1 COMMENT）；hr:pay:payslip 本人强制越权防护归 T4 权限层，
 * 薪资金段展示门控 hr:payroll:salary:view 同归 T4，本服务不做掩码。
 */
@Service("hrPayrollDetailApplicationService")
@RequiredArgsConstructor
public class HrPayrollDetailApplicationServiceImpl implements HrPayrollDetailApplicationService {

    private final HrPayrollDetailRepository payrollDetailRepository;

    private static final String NOT_FOUND = "核算明细不存在或已删除";

    @Override
    public PageResult<HrPayrollDetailVo> page(int pageNum, int pageSize, HrPayrollDetailQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrPayrollDetail condition = new HrPayrollDetail();
        if (query != null) {
            condition.setRunId(query.getRunId());
            condition.setUserId(query.getUserId());
            condition.setReceipt(query.getReceipt());
        }
        PageResult<HrPayrollDetail> page = payrollDetailRepository.selectPage(num, size, condition);
        return PageResult.of(page.getRows().stream().map(HrPayrollDetailVo::from).toList(),
                page.getTotal(), page.getPageNum(), page.getPageSize());
    }

    @Override
    public HrPayrollDetailVo detail(Long id) {
        if (id == null) {
            throw new ServiceException("核算明细 id 不能为空");
        }
        HrPayrollDetail exist = payrollDetailRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return HrPayrollDetailVo.from(exist);
    }

    @Override
    public List<HrPayrollDetailVo> listByUserMonth(Long userId, String month) {
        // 任一参数空白/null 仓储返回空列表（工资条本人查询，T5 端点消费）
        return payrollDetailRepository.selectByUserMonth(userId, month).stream()
                .map(HrPayrollDetailVo::from)
                .toList();
    }
}
