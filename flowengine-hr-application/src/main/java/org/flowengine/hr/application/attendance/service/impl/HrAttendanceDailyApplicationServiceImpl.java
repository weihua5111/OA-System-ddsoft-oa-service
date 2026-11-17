package org.flowengine.hr.application.attendance.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.hr.application.attendance.query.HrAttendanceDailyQuery;
import org.flowengine.hr.application.attendance.service.HrAttendanceDailyApplicationService;
import org.flowengine.hr.application.core.support.HrDates;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.domain.attendance.entity.HrAttendanceDaily;
import org.flowengine.hr.domain.attendance.repository.HrAttendanceDailyRepository;
import org.flowengine.hr.domain.common.PageResult;
import org.springframework.stereotype.Service;

/**
 * 考勤日汇总应用服务实现（只读 page/detail）。
 * 20261117-chenweihua：日汇总是派生投影，写经 T5 聚合服务（前端 recalcDaily 后台态 no-op 同口径，
 * 避免与后端聚合双写冲突）；契约 date 映射 workDate 列；留痕在源头写入（打卡/单据），重算本身不记台账。
 */
@Service("hrAttendanceDailyApplicationService")
@RequiredArgsConstructor
public class HrAttendanceDailyApplicationServiceImpl implements HrAttendanceDailyApplicationService {

    private final HrAttendanceDailyRepository attendanceDailyRepository;

    private static final String NOT_FOUND = "考勤日汇总不存在或已删除";

    @Override
    public PageResult<HrAttendanceDaily> page(int pageNum, int pageSize, HrAttendanceDailyQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrAttendanceDaily condition = new HrAttendanceDaily();
        if (query != null) {
            condition.setUserId(query.getUserId());
            condition.setWorkDate(HrDates.parse(query.getDate(), "考勤"));
            condition.setShiftId(query.getShiftId());
            condition.setStatus(query.getStatus());
        }
        return attendanceDailyRepository.selectPage(num, size, condition);
    }

    @Override
    public HrAttendanceDaily detail(Long id) {
        if (id == null) {
            throw new ServiceException("考勤日汇总 id 不能为空");
        }
        HrAttendanceDaily exist = attendanceDailyRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }
}
