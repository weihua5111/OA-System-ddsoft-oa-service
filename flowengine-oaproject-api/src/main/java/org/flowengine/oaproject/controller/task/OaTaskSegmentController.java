package org.flowengine.oaproject.controller.task;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import jakarta.validation.Valid;
import org.flowengine.common.core.domain.R;
import org.flowengine.oaproject.task.application.dto.OaTaskSegmentDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskSegmentVO;
import org.flowengine.oaproject.task.application.service.OaTaskSegmentService;
import org.flowengine.oaproject.task.common.constant.OaTaskConstants;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 任务拆分段Controller（B-P2-06 甘特拆条）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@RestController
@RequestMapping("/oa/task/segment")
@Validated
public class OaTaskSegmentController extends OaTaskBaseController {

    private final OaTaskSegmentService segmentService;

    public OaTaskSegmentController(OaTaskSegmentService segmentService) {
        this.segmentService = segmentService;
    }

    @GetMapping("/list/{taskId}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_SEGMENT)
    public R<?> list(@PathVariable Long taskId) {
        List<OaTaskSegmentVO> list = segmentService.listByTask(taskId);
        return R.ok(list);
    }

    @PostMapping("/create")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_SEGMENT)
    @SaCheckPermission("task:segment:add")
    public R<?> create(@RequestBody @Valid OaTaskSegmentDTO dto) {
        Long id = segmentService.create(dto, getCurrentUserId());
        return R.ok(id);
    }

    @PutMapping("/update/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_SEGMENT)
    @SaCheckPermission("task:segment:edit")
    public R<?> update(@PathVariable Long id, @RequestBody @Valid OaTaskSegmentDTO dto) {
        segmentService.update(id, dto, getCurrentUserId());
        return R.ok();
    }

    @DeleteMapping("/delete/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_SEGMENT)
    @SaCheckPermission("task:segment:remove")
    public R<?> delete(@PathVariable Long id) {
        segmentService.delete(id);
        return R.ok();
    }

    }