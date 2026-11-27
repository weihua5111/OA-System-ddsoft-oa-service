package org.flowengine.hr.api.attendance;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.hr.application.attendance.query.HrLeaveBalanceLogQuery;
import org.flowengine.hr.application.attendance.service.HrLeaveBalanceLogApplicationService;
import org.flowengine.hr.domain.attendance.entity.HrLeaveBalanceLog;
import org.flowengine.hr.domain.common.PageResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 假期余额账本接口（B1 考勤假期域资源 leaveBalanceLog，hr_leave_balance_log 只增不改不删）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（hr:att:* 6 码，T1 登记 menu_id 12420-12425）：
 * 读 hr:att:balance；无写端点（create 仅由余额写服务内部 append 留痕，刻意不暴露 POST/PUT/DELETE，
 * 任何人不得经接口改写余额流水，照 B0 changeLog 只增口径）。
 *
 * <p>T3 服务仅 page+create 无 detail 方法，按需求说明「detail 若 T3 无方法则只 list」只建 list。
 * list 直接返回 TableDataInfo（顶层 rows）；显式 bean 名。
 */
@Slf4j
@RestController("hrLeaveBalanceLogController")
@RequestMapping("/hr/leaveBalanceLog")
@RequiredArgsConstructor
public class HrLeaveBalanceLogController {

    private final HrLeaveBalanceLogApplicationService leaveBalanceLogService;

    @SaCheckPermission("hr:att:balance")
    @GetMapping("/list")
    public TableDataInfo<HrLeaveBalanceLog> list(@RequestParam(defaultValue = "1") int pageNum,
                                                 @RequestParam(defaultValue = "10") int pageSize,
                                                 HrLeaveBalanceLogQuery query) {
        PageResult<HrLeaveBalanceLog> result = leaveBalanceLogService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }
}
