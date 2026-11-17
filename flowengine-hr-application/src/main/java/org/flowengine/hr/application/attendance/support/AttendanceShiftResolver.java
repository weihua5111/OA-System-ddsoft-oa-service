package org.flowengine.hr.application.attendance.support;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.domain.attendance.entity.HrAttendanceGroup;
import org.flowengine.hr.domain.attendance.entity.HrSchedule;
import org.flowengine.hr.domain.attendance.entity.HrShift;
import org.flowengine.hr.domain.attendance.repository.HrAttendanceGroupRepository;
import org.flowengine.hr.domain.attendance.repository.HrScheduleRepository;
import org.flowengine.hr.domain.attendance.repository.HrShiftRepository;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * 班次解析共享组件（attendance-effects.ts L66-72 shiftOfUser 仓储等价）。
 * 20261117-chenweihua：T5 从 HrAttRequestApplicationServiceImpl 私有方法原样抽出（逻辑逐字不变），
 * 供单据 CRUD（模型校验/时长计算）与聚合服务（recalcDaily 日判定）共用，杜绝两处口径漂移。
 *
 * <p>解析顺序：排班行优先 → 考勤组班次 → 默认首班次。
 * 默认班次：前端取 hdb.shifts[0]（种子插入序首个=标准班）；后端仓储分页按 create_time 倒序，
 * 取末行即最早创建行等价（班次量级远小于 500 上限；超上限时退化为页内最早，注释注明）。
 * 考勤组命中：前端取数组首个成员组；后端按 create_time 倒序遍历取首个命中组（多组成员归属歧义同前端存在，
 * 顺序口径差异已在交付报告注明）。组命中但班次已删 → 返回 null（前端 find undefined 同口径，不再落默认班次）。
 *
 * <p>退化行为补注（20261117-chenweihua R1 Minor-4，不改逻辑）：考勤组/班次双页扫描各只取首页
 * （create_time 倒序，上限 HrPages.MAX_PAGE_SIZE=500）——组成员超页时页外命中组漏判（退化落默认班次分支），
 * 班次超页时「末行=最早创建行」等价失效（退化为页内最早）。演示态量级远小于上限；后续下推方向：
 * 仓储专查替代全页扫描（按成员包含条件查组 / 按 create_time 升序 limit 1 取首班次）。
 */
@Component("attendanceShiftResolver")
@RequiredArgsConstructor
public class AttendanceShiftResolver {

    private final HrShiftRepository shiftRepository;
    private final HrScheduleRepository scheduleRepository;
    private final HrAttendanceGroupRepository attendanceGroupRepository;

    /** 解析员工某日班次；date 为 'yyyy-MM-dd'（非法/空串落考勤组/默认班次分支），无班次返回 null */
    public HrShift resolveShift(Long userId, String date) {
        if (date != null) {
            try {
                HrSchedule sch = scheduleRepository.selectByUserDate(userId, LocalDate.parse(date));
                if (sch != null) {
                    return shiftRepository.selectById(sch.getShiftId());
                }
            } catch (DateTimeParseException e) {
                // 日期非法（历法不存在）：前端字符串比对无命中同口径，落考勤组/默认班次分支
            }
        }
        List<HrAttendanceGroup> groups = attendanceGroupRepository
                .selectPage(1, HrPages.MAX_PAGE_SIZE, null).getRows();
        for (HrAttendanceGroup group : groups) {
            if (memberContains(group.getMemberIds(), userId)) {
                return shiftRepository.selectById(group.getShiftId());
            }
        }
        List<HrShift> shifts = shiftRepository.selectPage(1, HrPages.MAX_PAGE_SIZE, null).getRows();
        return shifts.isEmpty() ? null : shifts.get(shifts.size() - 1);
    }

    /** memberIds JSON 数组成员判定（字符串/数字 id 兼容；解析失败视为非成员，不阻断单据校验） */
    private boolean memberContains(String memberIdsJson, Long userId) {
        if (StringUtils.isBlank(memberIdsJson)) {
            return false;
        }
        try {
            List<Object> members = JsonUtils.parseArray(memberIdsJson, Object.class);
            if (members == null) {
                return false;
            }
            String target = String.valueOf(userId);
            for (Object member : members) {
                if (target.equals(String.valueOf(member))) {
                    return true;
                }
            }
        } catch (Exception e) {
            return false;
        }
        return false;
    }
}
