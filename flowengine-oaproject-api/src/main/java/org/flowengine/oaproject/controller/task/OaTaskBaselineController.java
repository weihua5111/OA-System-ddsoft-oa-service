package org.flowengine.oaproject.controller.task;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import jakarta.validation.Valid;
import org.flowengine.common.core.domain.R;
import org.flowengine.oaproject.task.application.dto.OaTaskBaselineCompareVO;
import org.flowengine.oaproject.task.application.dto.OaTaskBaselineCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskBaselineVO;
import org.flowengine.oaproject.task.application.service.OaTaskBaselineService;
import org.flowengine.oaproject.task.common.constant.OaTaskConstants;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 多版本基线Controller（B-P2-05）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@RestController
@RequestMapping("/oa/task/baseline")
@Validated
public class OaTaskBaselineController extends OaTaskBaseController {

    private final OaTaskBaselineService baselineService;

    public OaTaskBaselineController(OaTaskBaselineService baselineService) {
        this.baselineService = baselineService;
    }

    /**
     * 保存当前状态为一版新基线。
     */
    @PostMapping("/save")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_BASELINE)
    @SaCheckPermission("task:baseline:add")
    public R<?> save(@RequestBody @Valid OaTaskBaselineCreateDTO dto) {
        Long id = baselineService.save(dto, getCurrentUserId());
        return R.ok(id);
    }

    /**
     * 查询基线版本列表。
     */
    @GetMapping("/list")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_BASELINE)
    public R<?> list(@RequestParam(required = false) Long projectId) {
        List<OaTaskBaselineVO> list = baselineService.list(projectId);
        return R.ok(list);
    }

    /**
     * 切换当前生效基线。
     */
    @PutMapping("/switch/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_BASELINE)
    @SaCheckPermission("task:baseline:switch")
    public R<?> switchTo(@PathVariable Long id) {
        baselineService.switchTo(id);
        return R.ok();
    }

    /**
     * 对比两版基线差异。
     */
    @GetMapping("/compare")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_BASELINE)
    public R<?> compare(@RequestParam Long baseId, @RequestParam Long targetId) {
        List<OaTaskBaselineCompareVO> diffs = baselineService.compare(baseId, targetId);
        return R.ok(diffs);
    }

    /** 基线快照明细（P2-07：前端双条对比） */
    @GetMapping("/items/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_BASELINE)
    public R<?> items(@PathVariable Long id) {
        return R.ok(baselineService.items(id));
    }

    /**
     * 删除基线版本。
     */
    @DeleteMapping("/delete/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_BASELINE)
    @SaCheckPermission("task:baseline:remove")
    public R<?> delete(@PathVariable Long id) {
        baselineService.delete(id);
        return R.ok();
    }
}