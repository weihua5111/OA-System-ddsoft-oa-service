package org.flowengine.hr.application.attendance.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.hr.application.attendance.query.HrAttendanceMonthlyQuery;
import org.flowengine.hr.application.attendance.service.HrAttendanceMonthlyApplicationService;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.domain.attendance.entity.HrAttendanceMonthly;
import org.flowengine.hr.domain.attendance.repository.HrAttendanceMonthlyRepository;
import org.flowengine.hr.domain.common.PageResult;
import org.springframework.stereotype.Service;

/**
 * 考勤月报应用服务实现（只读 page/detail）。
 * 20261117-chenweihua：月报是派生投影（aggregateDaily 聚合 + 加班单据回填，T5 写路径），
 * 锁定字段 locked/lockedBy/lockedTime 只读（锁定/解锁 T5 服务维护，TC-ATT-09/10）；
 * 锁定后禁改由 T5 聚合/锁定服务把关，本只读服务不涉写裁决。
 */
@Service("hrAttendanceMonthlyApplicationService")
@RequiredArgsConstructor
public class HrAttendanceMonthlyApplicationServiceImpl implements HrAttendanceMonthlyApplicationService {

    private final HrAttendanceMonthlyRepository attendanceMonthlyRepository;

    private static final String NOT_FOUND = "考勤月报不存在或已删除";

    @Override
    public PageResult<HrAttendanceMonthly> page(int pageNum, int pageSize, HrAttendanceMonthlyQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrAttendanceMonthly condition = new HrAttendanceMonthly();
        if (query != null) {
            condition.setUserId(query.getUserId());
            condition.setMonth(query.getMonth());
            condition.setLocked(query.getLocked());
        }
        return attendanceMonthlyRepository.selectPage(num, size, condition);
    }

    @Override
    public HrAttendanceMonthly detail(Long id) {
        if (id == null) {
            throw new ServiceException("考勤月报 id 不能为空");
        }
        HrAttendanceMonthly exist = attendanceMonthlyRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }
}
