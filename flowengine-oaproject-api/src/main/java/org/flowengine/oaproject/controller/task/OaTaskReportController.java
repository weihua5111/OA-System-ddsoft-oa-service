package org.flowengine.oaproject.controller.task;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import jakarta.validation.Valid;
import org.flowengine.common.core.domain.R;
import org.flowengine.oaproject.task.application.dto.*;
import org.flowengine.oaproject.task.application.service.OaTaskReportService;
import org.flowengine.oaproject.task.common.constant.OaTaskConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * OA任务汇报Controller
 *
 * @author 陈伟华
 * @since JDK 25
 */
@RestController
@RequestMapping("/oa/task/report")
@Validated
public class OaTaskReportController extends OaTaskBaseController {

    private static final Logger log = LoggerFactory.getLogger(OaTaskReportController.class);

    private final OaTaskReportService reportService;

    public OaTaskReportController(OaTaskReportService reportService) {
        this.reportService = reportService;
    }

    /**
     * 获取汇报列表
     */
    @GetMapping("/list/{taskId}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    public R<?> getReportList(@PathVariable Long taskId) {
        List<OaTaskReportVO> reports = reportService.getReportList(taskId);
        return R.ok(reports);
    }

    /**
     * 获取汇报列表（兼容前端查询参数格式）
     * 前端调用: GET /oa/task/report/list?orderId=xxx&type=1
     */
    @GetMapping("/list")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    public R<?> getReportListByParams(
            @RequestParam(required = false) String orderId,
            @RequestParam(required = false) Integer type) {
        List<OaTaskReportVO> reports;
        if (orderId != null && !orderId.isEmpty()) {
            reports = reportService.getReportListByOrderId(orderId);
        } else {
            reports = reportService.getReportListByUserId(getCurrentUserId());
        }
        return R.ok(reports);
    }

    /**
     * 分页查询汇报
     */
    @GetMapping("/page/{taskId}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    public R<?> getReportPage(
            @PathVariable Long taskId,
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int pageSize) {
        IPage<OaTaskReportVO> page = reportService.getReportPage(taskId, pageNo, pageSize);
        return R.ok(page);
    }

    /**
     * 获取汇报详情
     */
    @GetMapping("/detail/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    public R<?> getReportDetail(@PathVariable Long id) {
        OaTaskReportVO report = reportService.getReportDetail(id);
        return R.ok(report);
    }

    /**
     * 创建汇报
     */
    @PostMapping("/create")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:report:add")
    public R<?> createReport(@RequestBody @Valid OaTaskReportCreateDTO dto) {
        long start = System.currentTimeMillis();
        Long userId = getCurrentUserId();
        String userName = getCurrentUserUserName();

        Long id = reportService.createReport(dto, userId, userName);
        log.info("[Performance] Report created, id={}, cost={}ms", id, System.currentTimeMillis() - start);
        return R.ok(id);
    }

    /**
     * 更新汇报
     */
    @PutMapping("/update/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:report:edit")
    public R<?> updateReport(@PathVariable Long id, @RequestBody @Valid OaTaskReportCreateDTO dto) {
        reportService.updateReport(id, dto, getCurrentUserId());
        return R.ok();
    }

    /**
     * 删除汇报
     */
    @DeleteMapping("/delete/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:report:remove")
    public R<?> deleteReport(@PathVariable Long id) {
        reportService.deleteReport(id, getCurrentUserId());
        return R.ok();
    }

    /**
     * 点赞汇报
     */
    @PostMapping("/like/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:report:like")
    public R<?> likeReport(@PathVariable Long id) {
        reportService.likeReport(id);
        return R.ok();
    }

    /**
     * 获取我的汇报
     */
    @GetMapping("/my")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    public R<?> getMyReports() {
        List<OaTaskReportVO> reports = reportService.getMyReports(getCurrentUserId());
        return R.ok(reports);
    }

    /**
     * 上级批阅汇报（B-P1-05）
     */
    @PutMapping("/review/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_REPORT)
    @SaCheckPermission("task:report:review")
    public R<?> reviewReport(@PathVariable Long id, @RequestBody @Valid OaTaskReportReviewDTO dto) {
        reportService.reviewReport(id, dto, getCurrentUserId(), getCurrentUserUserName());
        return R.ok();
    }

    /**
     * 批阅整改一键转为任务检查项（B-P1-05 闭环）
     *
     * <p>20261023-chenweihua：新增 subTaskId，检查事项必须关联本任务的直接子任务，
     * 缺失时由服务层返回「请先在任务分解中新建子任务」。
     */
    @PostMapping("/convert/{reportId}/checklist")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_REPORT)
    @SaCheckPermission("task:report:convert")
    public R<?> convertToChecklist(@PathVariable Long reportId,
                                   @RequestParam String content,
                                   @RequestParam Long subTaskId) {
        Long itemId = reportService.convertToChecklist(reportId, content, subTaskId, getCurrentUserId());
        return R.ok(itemId);
    }

    /**
     * 团队周报汇总（B-P1-05）
     */
    @GetMapping("/team-summary")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_REPORT)
    public R<?> teamSummary(@RequestParam(required = false) String workDatePrefix,
                            @RequestParam(defaultValue = "100") int limit) {
        List<OaTaskTeamSummaryVO> summary = reportService.teamSummary(workDatePrefix, limit);
        return R.ok(summary);
    }

    /**
     * 负责人结项汇报：汇报内容 + 逐条评价参与人汇报 + 标记整体完成，合一步提交
     *
     * <p>20261023-chenweihua：评价门槛在服务层校验（存在未评价的参与人汇报即拒绝），
     * 通过后自动回写任务状态/进度，因此权限沿用 review。
     */
    @PostMapping("/closing")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_REPORT)
    @SaCheckPermission("task:report:review")
    public R<?> submitClosingReport(@RequestBody @Valid OaTaskClosingReportDTO dto) {
        Long reportId = reportService.submitClosingReport(dto, getCurrentUserId(), getCurrentUserUserName());
        return R.ok(reportId);
    }

    /**
     * 参与人汇报统计：是否有汇报、汇报次数、是否完成、是否超时、未评价条数
     *
     * <p>20261023-chenweihua：只读聚合，任务详情的汇报面板据此渲染成员状态列。
     */
    @GetMapping("/stats/{taskId}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_REPORT)
    public R<?> getMemberReportStats(@PathVariable Long taskId) {
        return R.ok(reportService.getMemberReportStats(taskId));
    }

    }
