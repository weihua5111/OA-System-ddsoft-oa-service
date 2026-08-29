package org.flowengine.oaproject.controller.task;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import jakarta.validation.Valid;
import org.flowengine.common.core.domain.R;
import org.flowengine.oaproject.task.application.dto.OaTaskRecurrenceDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskRecurrenceVO;
import org.flowengine.oaproject.task.application.service.OaTaskRecurrenceService;
import org.flowengine.oaproject.task.common.constant.OaTaskConstants;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 周期任务Controller（B-P2-06）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@RestController
@RequestMapping("/oa/task/recurrence")
@Validated
public class OaTaskRecurrenceController extends OaTaskBaseController {

    private final OaTaskRecurrenceService recurrenceService;

    public OaTaskRecurrenceController(OaTaskRecurrenceService recurrenceService) {
        this.recurrenceService = recurrenceService;
    }

    @GetMapping("/list/{taskId}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_SEGMENT)
    public R<?> list(@PathVariable Long taskId) {
        List<OaTaskRecurrenceVO> list = recurrenceService.listByTask(taskId);
        return R.ok(list);
    }

    @PostMapping("/create")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_SEGMENT)
    @SaCheckPermission("task:recurrence:add")
    public R<?> create(@RequestBody @Valid OaTaskRecurrenceDTO dto) {
        Long id = recurrenceService.create(dto, getCurrentUserId());
        return R.ok(id);
    }

    @PutMapping("/update/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_SEGMENT)
    @SaCheckPermission("task:recurrence:edit")
    public R<?> update(@PathVariable Long id, @RequestBody @Valid OaTaskRecurrenceDTO dto) {
        recurrenceService.update(id, dto, getCurrentUserId());
        return R.ok();
    }

    @PutMapping("/toggle/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_SEGMENT)
    @SaCheckPermission("task:recurrence:edit")
    public R<?> toggle(@PathVariable Long id, @RequestParam Integer enabled) {
        recurrenceService.toggle(id, enabled);
        return R.ok();
    }

    @DeleteMapping("/delete/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_SEGMENT)
    @SaCheckPermission("task:recurrence:remove")
    public R<?> delete(@PathVariable Long id) {
        recurrenceService.delete(id);
        return R.ok();
    }

    }