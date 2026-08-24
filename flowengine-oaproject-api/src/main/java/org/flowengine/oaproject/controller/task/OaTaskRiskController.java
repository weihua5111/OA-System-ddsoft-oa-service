package org.flowengine.oaproject.controller.task;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.metadata.IPage;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import jakarta.validation.Valid;
import org.flowengine.common.core.domain.R;
import org.flowengine.oaproject.task.application.dto.OaTaskRiskUrgeDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskRiskVO;
import org.flowengine.oaproject.task.application.service.OaTaskRiskService;
import org.flowengine.oaproject.task.common.constant.OaTaskConstants;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 任务风险事件Controller（B-P2-01）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@RestController
@RequestMapping("/oa/task/risk")
@Validated
public class OaTaskRiskController extends OaTaskBaseController {

    private final OaTaskRiskService riskService;

    public OaTaskRiskController(OaTaskRiskService riskService) {
        this.riskService = riskService;
    }

    /**
     * 分页查询风险事件。
     */
    @GetMapping("/list")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_RISK)
    public R<?> list(@RequestParam(required = false) Long taskId,
                     @RequestParam(required = false) Integer status,
                     @RequestParam(required = false) String riskType,
                     @RequestParam(defaultValue = "1") long pageNo,
                     @RequestParam(defaultValue = "20") long pageSize) {
        IPage<OaTaskRiskVO> page = riskService.listRisk(taskId, status, riskType, pageNo, pageSize);
        return R.ok(page);
    }

    /**
     * 一键督办。
     */
    @PostMapping("/urge/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_RISK)
    @SaCheckPermission("task:risk:urge")
    public R<?> urge(@PathVariable Long id, @RequestBody(required = false) @Valid OaTaskRiskUrgeDTO dto) {
        riskService.urge(id, dto == null ? null : dto.comment(),
                getCurrentUserId(), getCurrentUserName());
        return R.ok();
    }

    /**
     * 一键解决。
     */
    @PutMapping("/resolve/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_RISK)
    @SaCheckPermission("task:risk:resolve")
    public R<?> resolve(@PathVariable Long id) {
        riskService.resolve(id, getCurrentUserId());
        return R.ok();
    }

    /**
     * 手动触发一次风险扫描。
     */
    @PostMapping("/scan")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_RISK)
    @SaCheckPermission("task:risk:scan")
    public R<?> scan() {
        int created = riskService.scanRisks();
        return R.ok(created);
    }

    }