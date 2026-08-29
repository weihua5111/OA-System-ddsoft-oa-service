package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.CheckInOptionService;
import org.flowengine.admin.application.business.dto.CheckInOptionDTO;
import org.flowengine.common.core.domain.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 考勤设置控制器
 * 前后端对齐 - 适配前端 clock-setting.vue 组件
 *
 * 前端调用路径：
 * - GET /system/checkIn/getCheckInOption - 获取考勤配置
 * - POST /system/checkIn/saveCheckInOption - 保存考勤配置
 *
 * @author FlowEngine对齐开发
 */
@Slf4j
@Validated
@RestController("feCheckInOptionController")
@RequestMapping("/system/checkIn")
@RequiredArgsConstructor
@Tag(name = "考勤设置API", description = "考勤设置前后端对齐接口")
public class CheckInOptionController {

    private final CheckInOptionService checkInOptionService;

    /**
     * 获取考勤配置
     *
     * 对应前端: fetchGetCheckInOption()
     * 返回完整的考勤配置数据，包含：
     * - 位置考勤设置列表
     * - PC考勤人员
     * - 打卡按钮限制设置
     * - 打卡提醒设置
     */
    @Operation(summary = "获取考勤配置", description = "获取考勤设置完整配置数据")
    @SaCheckPermission("system:checkin:option")
    @GetMapping("/getCheckInOption")
    public R<CheckInOptionDTO> getCheckInOption() {
        log.debug("[考勤设置] 获取考勤配置");
        CheckInOptionDTO option = checkInOptionService.getCheckInOption();
        return R.ok(option);
    }

    /**
     * 保存考勤配置
     *
     * 对应前端: fetchSaveCheckInOption(data)
     * 保存完整的考勤配置数据，包含：
     * - 位置考勤设置列表
     * - PC考勤人员
     * - 打卡按钮限制设置
     * - 打卡提醒设置
     */
    @Operation(summary = "保存考勤配置", description = "保存考勤设置完整配置数据")
    @SaCheckPermission("system:checkin:option")
    @PostMapping("/saveCheckInOption")
    public R<Void> saveCheckInOption(@RequestBody CheckInOptionDTO option) {
        log.debug("[考勤设置] 保存考勤配置: {}", option);
        boolean success = checkInOptionService.saveCheckInOption(option);
        return success ? R.ok() : R.fail("保存考勤配置失败");
    }
}
