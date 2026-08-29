package org.flowengine.oaproject.controller.task;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import jakarta.validation.Valid;
import org.flowengine.common.core.domain.R;
import org.flowengine.oaproject.task.application.dto.OaTaskWorklogCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskWorklogVO;
import org.flowengine.oaproject.task.application.service.OaTaskWorklogService;
import org.flowengine.oaproject.task.common.constant.OaTaskConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * OA任务工时填报与审批Controller（B-P1-04）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@RestController
@RequestMapping("/oa/task/worklog")
@Validated
public class OaTaskWorklogController extends OaTaskBaseController {

    private static final Logger log = LoggerFactory.getLogger(OaTaskWorklogController.class);

    private final OaTaskWorklogService worklogService;

    public OaTaskWorklogController(OaTaskWorklogService worklogService) {
        this.worklogService = worklogService;
    }

    /**
     * 查询任务工时记录
     */
    @GetMapping("/list/{taskId}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_WORKLOG)
    public R<?> listByTask(@PathVariable Long taskId) {
        List<OaTaskWorklogVO> list = worklogService.listByTask(taskId);
        return R.ok(list);
    }

    /**
     * 查询我的工时（可按审批状态过滤）
     */
    @GetMapping("/mine")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_WORKLOG)
    public R<?> mine(@RequestParam(required = false) Integer status) {
        List<OaTaskWorklogVO> list = worklogService.listMine(getCurrentUserId(), status);
        return R.ok(list);
    }

    /**
     * 填报工时（进入待审批，单日超标准自动预警）
     */
    @PostMapping("/create")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_WORKLOG)
    @SaCheckPermission("task:worklog:add")
    public R<?> create(@RequestBody @Valid OaTaskWorklogCreateDTO dto) {
        return R.ok(worklogService.create(dto, getCurrentUserId()));
    }

    /**
     * 审批通过工时
     */
    @PutMapping("/approve/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_WORKLOG)
    @SaCheckPermission("task:worklog:approve")
    public R<?> approve(@PathVariable Long id, @RequestParam(required = false) String comment) {
        worklogService.approve(id, comment, getCurrentUserId(), getCurrentUserUserName());
        return R.ok();
    }

    /**
     * 审批驳回工时
     */
    @PutMapping("/reject/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_WORKLOG)
    @SaCheckPermission("task:worklog:reject")
    public R<?> reject(@PathVariable Long id, @RequestParam(required = false) String comment) {
        worklogService.reject(id, comment, getCurrentUserId(), getCurrentUserUserName());
        return R.ok();
    }

    }