package org.flowengine.oaproject.controller.task;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import jakarta.validation.Valid;
import org.flowengine.common.core.domain.R;
import org.flowengine.oaproject.task.application.dto.OaTaskCostCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskCostSummaryVO;
import org.flowengine.oaproject.task.application.dto.OaTaskCostVO;
import org.flowengine.oaproject.task.application.service.OaTaskCostService;
import org.flowengine.oaproject.task.common.constant.OaTaskConstants;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 任务成本台账Controller（B-P4-02）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@RestController
@RequestMapping("/oa/task/cost")
@Validated
public class OaTaskCostController extends OaTaskBaseController {

    private final OaTaskCostService costService;

    public OaTaskCostController(OaTaskCostService costService) {
        this.costService = costService;
    }

    /**
     * 新增成本记录。
     */
    @PostMapping("/create")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_COST)
    @SaCheckPermission("task:cost:add")
    public R<Long> create(@RequestBody @Valid OaTaskCostCreateDTO dto) {
        return R.ok(costService.add(dto, getCurrentUserId()));
    }

    /**
     * 成本明细列表。
     */
    @GetMapping("/list")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_COST)
    public R<List<OaTaskCostVO>> list(@RequestParam Long taskId) {
        return R.ok(costService.list(taskId));
    }

    /**
     * 成本汇总（含超支预警）。
     */
    @GetMapping("/summary")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_COST)
    public R<OaTaskCostSummaryVO> summary(@RequestParam Long taskId) {
        return R.ok(costService.summary(taskId));
    }

    /**
     * 删除成本记录。
     */
    @DeleteMapping("/delete/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_COST)
    @SaCheckPermission("task:cost:remove")
    public R<Void> delete(@PathVariable Long id) {
        costService.delete(id);
        return R.ok();
    }

    }