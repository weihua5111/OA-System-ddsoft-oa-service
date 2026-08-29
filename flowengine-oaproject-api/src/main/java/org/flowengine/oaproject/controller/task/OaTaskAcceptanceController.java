package org.flowengine.oaproject.controller.task;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import jakarta.validation.Valid;
import org.flowengine.common.core.domain.R;
import org.flowengine.oaproject.task.application.dto.OaTaskAcceptanceCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskAcceptanceVO;
import org.flowengine.oaproject.task.application.service.OaTaskAcceptanceService;
import org.flowengine.oaproject.task.common.constant.OaTaskConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * OA任务验收Controller（B-P1-01）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@RestController
@RequestMapping("/oa/task/acceptance")
@Validated
public class OaTaskAcceptanceController extends OaTaskBaseController {

    private static final Logger log = LoggerFactory.getLogger(OaTaskAcceptanceController.class);

    private final OaTaskAcceptanceService acceptanceService;

    public OaTaskAcceptanceController(OaTaskAcceptanceService acceptanceService) {
        this.acceptanceService = acceptanceService;
    }

    /**
     * 查询任务验收历史
     */
    @GetMapping("/list/{taskId}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_ACCEPTANCE)
    public R<?> listByTask(@PathVariable Long taskId) {
        List<OaTaskAcceptanceVO> list = acceptanceService.listByTask(taskId);
        return R.ok(list);
    }

    /**
     * 查询验收单详情
     */
    @GetMapping("/detail/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_ACCEPTANCE)
    public R<?> detail(@PathVariable Long id) {
        return R.ok(acceptanceService.detail(id));
    }

    /**
     * 创建验收单（单人/会签/逐级）
     */
    @PostMapping("/create")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_ACCEPTANCE)
    @SaCheckPermission("task:acceptance:add")
    public R<?> create(@RequestBody @Valid OaTaskAcceptanceCreateDTO dto) {
        return R.ok(acceptanceService.create(dto, getCurrentUserId(), getCurrentUserUserName()));
    }

    /**
     * 验收通过
     */
    @PutMapping("/approve/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_ACCEPTANCE)
    @SaCheckPermission("task:acceptance:edit")
    public R<?> approve(@PathVariable Long id,
                        @RequestParam(required = false) Integer score,
                        @RequestParam(required = false) String comment) {
        acceptanceService.approve(id, score, comment, getCurrentUserId(), getCurrentUserUserName());
        return R.ok();
    }

    /**
     * 验收驳回（退回进行中，需填原因）
     */
    @PutMapping("/reject/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_ACCEPTANCE)
    @SaCheckPermission("task:acceptance:edit")
    public R<?> reject(@PathVariable Long id, @RequestParam String reason) {
        acceptanceService.reject(id, reason, getCurrentUserId(), getCurrentUserUserName());
        return R.ok();
    }
}