package org.flowengine.oaproject.controller.task;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import jakarta.validation.Valid;
import org.flowengine.common.core.domain.R;
import org.flowengine.oaproject.task.application.dto.OaTaskClaimCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskClaimVO;
import org.flowengine.oaproject.task.application.dto.OaTaskRecommendVO;
import org.flowengine.oaproject.task.application.service.OaTaskClaimService;
import org.flowengine.oaproject.task.common.constant.OaTaskConstants;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 智能分配与抢单池Controller（B-P3-03）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@RestController
@RequestMapping("/oa/task/claim")
@Validated
public class OaTaskClaimController extends OaTaskBaseController {

    private final OaTaskClaimService claimService;

    public OaTaskClaimController(OaTaskClaimService claimService) {
        this.claimService = claimService;
    }

    /**
     * 发布开抢。
     */
    @PostMapping("/open")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_CLAIM)
    @SaCheckPermission("task:claim:add")
    public R<Long> open(@RequestBody @Valid OaTaskClaimCreateDTO dto) {
        return R.ok(claimService.openPool(dto, getCurrentUserId()));
    }

    /**
     * 抢单池列表。
     */
    @GetMapping("/list")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_CLAIM)
    public R<List<OaTaskClaimVO>> list(@RequestParam(required = false) Integer status) {
        return R.ok(claimService.listPool(status));
    }

    /**
     * 认领。
     */
    @PostMapping("/take/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_CLAIM)
    @SaCheckPermission("task:claim:take")
    public R<Void> take(@PathVariable Long id) {
        claimService.claim(id, getCurrentUserId(), getCurrentUserName());
        return R.ok();
    }

    /**
     * 智能推荐候选（按技能命中+负载排序）。
     */
    @GetMapping("/recommend")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_CLAIM)
    public R<List<OaTaskRecommendVO>> recommend(@RequestParam Long taskId,
                                                @RequestParam(defaultValue = "10") int limit) {
        return R.ok(claimService.recommend(taskId, limit));
    }

    /**
     * 保存当前用户技能标签（覆盖式）。
     */
    @PostMapping("/skills")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_CLAIM)
    @SaCheckPermission("task:claim:edit")
    public R<Void> saveSkills(@RequestBody List<String> tags) {
        claimService.saveUserSkills(getCurrentUserId(), tags);
        return R.ok();
    }

    /**
     * 查询用户技能标签。
     */
    @GetMapping("/skills/user")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_CLAIM)
    public R<List<String>> userSkills(@RequestParam(required = false) Long userId) {
        return R.ok(claimService.listUserSkills(userId != null ? userId : getCurrentUserId()));
    }

    /**
     * 查询任务技能要求。
     */
    @GetMapping("/skills/task")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_CLAIM)
    public R<List<String>> taskSkills(@RequestParam Long taskId) {
        return R.ok(claimService.listTaskSkills(taskId));
    }

    }