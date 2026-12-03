package org.flowengine.oaproject.controller.task;

import com.baomidou.mybatisplus.core.metadata.IPage;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import org.flowengine.common.core.domain.R;
import org.flowengine.oaproject.task.application.dto.OaTaskMonitorQueryDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskVO;
import org.flowengine.oaproject.task.application.service.OaTaskMonitorService;
import org.flowengine.oaproject.task.common.constant.OaTaskConstants;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 上级监控Controller（B-P2-02）：scope 查询 + 下钻。
 *
 */
@RestController
@RequestMapping("/oa/task/monitor")
@Validated
@SaCheckLogin
public class OaTaskMonitorController {

    private final OaTaskMonitorService monitorService;

    public OaTaskMonitorController(OaTaskMonitorService monitorService) {
        this.monitorService = monitorService;
    }

    /**
     * 按部门/成员 scope 分页查询任务（下钻数据源）。
     */
    @GetMapping("/page")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_MONITOR)
    public R<?> page(@RequestParam(required = false) String keyword,
                     @RequestParam(required = false) Long deptId,
                     @RequestParam(required = false) Long memberId,
                     @RequestParam(required = false) Integer status,
                     @RequestParam(required = false) Integer riskOnly,
                     @RequestParam(defaultValue = "1") long pageNo,
                     @RequestParam(defaultValue = "20") long pageSize) {
        OaTaskMonitorQueryDTO q = new OaTaskMonitorQueryDTO(keyword, deptId, memberId,
                status, riskOnly, pageNo, pageSize);
        IPage<OaTaskVO> page = monitorService.monitorPage(q);
        return R.ok(page);
    }

    /**
     * 仅风险任务的快速下钻。
     */
    @GetMapping("/risk")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_MONITOR)
    public R<?> riskOnly(@RequestParam(required = false) Long deptId,
                         @RequestParam(required = false) Long memberId) {
        OaTaskMonitorQueryDTO q = new OaTaskMonitorQueryDTO(null, deptId, memberId, null, 1, 1, 200);
        IPage<OaTaskVO> page = monitorService.monitorPage(q);
        return R.ok(page.getRecords());
    }
}