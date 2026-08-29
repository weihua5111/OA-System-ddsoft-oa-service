package org.flowengine.oaproject.controller.task;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import jakarta.validation.Valid;
import org.flowengine.common.core.domain.R;
import org.flowengine.oaproject.task.application.dto.OaTaskBatchScheduleDTO;
import org.flowengine.oaproject.task.application.service.OaTaskScheduleService;
import org.flowengine.oaproject.task.common.constant.OaTaskConstants;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 甘特批量排程Controller（B-P2-06）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@RestController
@RequestMapping("/oa/task/schedule")
@Validated
public class OaTaskScheduleController extends OaTaskBaseController {

    private final OaTaskScheduleService scheduleService;

    public OaTaskScheduleController(OaTaskScheduleService scheduleService) {
        this.scheduleService = scheduleService;
    }

    /**
     * 批量平移任务工期。
     */
    @PutMapping("/batch")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_SEGMENT)
    @SaCheckPermission("task:schedule:edit")
    public R<?> batch(@RequestBody @Valid OaTaskBatchScheduleDTO dto) {
        int updated = scheduleService.batchSchedule(dto.taskIds(), dto.shiftDays(),
                getCurrentUserId(), getCurrentUserName());
        return R.ok(updated);
    }

    }