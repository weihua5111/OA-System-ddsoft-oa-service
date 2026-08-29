package org.flowengine.oaproject.controller.task;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import jakarta.validation.Valid;
import org.flowengine.common.core.domain.R;
import org.flowengine.oaproject.task.application.dto.OaTaskReportDefDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskReportDefVO;
import org.flowengine.oaproject.task.application.service.OaTaskReportDefService;
import org.flowengine.oaproject.task.common.constant.OaTaskConstants;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 自定义报表Controller（B-P4-01）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@RestController
@RequestMapping("/oa/task/report-def")
@Validated
public class OaTaskReportDefController extends OaTaskBaseController {

    private final OaTaskReportDefService reportDefService;

    public OaTaskReportDefController(OaTaskReportDefService reportDefService) {
        this.reportDefService = reportDefService;
    }

    /**
     * 保存报表定义。
     */
    @PostMapping("/save")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_REPORT_DEF)
    @SaCheckPermission("task:report-def:add")
    public R<Long> save(@RequestBody @Valid OaTaskReportDefDTO dto) {
        return R.ok(reportDefService.save(dto, getCurrentUserId()));
    }

    /**
     * 查询我的报表定义。
     */
    @GetMapping("/list")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_REPORT_DEF)
    public R<List<OaTaskReportDefVO>> list() {
        return R.ok(reportDefService.listMine(getCurrentUserId()));
    }

    /**
     * 删除报表定义。
     */
    @DeleteMapping("/delete/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_REPORT_DEF)
    @SaCheckPermission("task:report-def:remove")
    public R<Void> delete(@PathVariable Long id) {
        reportDefService.delete(id, getCurrentUserId());
        return R.ok();
    }

    /**
     * 立即生成一次报表。
     */
    @PostMapping("/generate/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_REPORT_DEF)
    @SaCheckPermission("task:report-def:generate")
    public R<List<Map<String, Object>>> generate(@PathVariable Long id) {
        return R.ok(reportDefService.generate(id));
    }

    }