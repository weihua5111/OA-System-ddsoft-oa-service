package org.flowengine.admin.web.recruit;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.recruit.service.InterviewService;
import org.flowengine.admin.application.recruit.service.RecruitPostService;
import org.flowengine.admin.application.recruit.service.ResumeService;
import org.flowengine.admin.application.recruit.vo.RecruitStatisticsVO;
import org.flowengine.admin.domain.model.recruit.entity.InterviewEntity;
import org.flowengine.admin.domain.model.recruit.entity.RecruitPostEntity;
import org.flowengine.admin.domain.model.recruit.entity.ResumeEntity;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 招聘管理REST API - 招聘统计
 *
 */
@Slf4j
@RestController("feRecruitStatisticsController")
@RequiredArgsConstructor
@RequestMapping("/fe/oa/recruit/statistics")
@Tag(name = "招聘管理 - 招聘统计", description = "招聘统计相关接口")
@SaCheckLogin
public class RecruitStatisticsController {

    private final RecruitPostService recruitPostService;
    private final ResumeService resumeService;
    private final InterviewService interviewService;

    @GetMapping("/overview")
    @Operation(summary = "获取招聘统计概览")
    public R<RecruitStatisticsVO> overview() {
        RecruitStatisticsVO vo = new RecruitStatisticsVO();

        // 招聘信息统计
        List<RecruitPostEntity> allPosts = recruitPostService.page(
                new org.flowengine.admin.application.recruit.dto.RecruitPostQueryDTO()).getRecords();
        vo.setPostTotal(allPosts.size());
        vo.setRecruitingPost((int) allPosts.stream()
                .filter(p -> RecruitPostEntity.STATUS_RECRUITING.equals(p.getStatus())).count());
        vo.setFullPost((int) allPosts.stream()
                .filter(p -> RecruitPostEntity.STATUS_FULL.equals(p.getStatus())).count());
        vo.setOfflinePost((int) allPosts.stream()
                .filter(p -> RecruitPostEntity.STATUS_OFFLINE.equals(p.getStatus())).count());

        // 简历统计
        Map<String, Object> resumeStats = resumeService.getStatistics();
        vo.setResumeTotal((Integer) resumeStats.get("total"));
        vo.setPendingResume((Integer) resumeStats.get("pending"));
        vo.setPassedResume((Integer) resumeStats.get("passed"));
        vo.setRejectedResume((Integer) resumeStats.get("rejected"));
        vo.setTodayApply((Integer) resumeStats.get("todayApply"));

        // 面试安排统计
        List<InterviewEntity> allInterviews = interviewService.page(
                new org.flowengine.admin.application.recruit.dto.InterviewQueryDTO()).getRecords();
        vo.setInterviewTotal(allInterviews.size());
        vo.setPendingInterview((int) allInterviews.stream()
                .filter(i -> InterviewEntity.STATUS_PENDING.equals(i.getStatus())).count());
        vo.setCompletedInterview((int) allInterviews.stream()
                .filter(i -> InterviewEntity.STATUS_PASSED.equals(i.getStatus()) ||
                        InterviewEntity.STATUS_REJECTED.equals(i.getStatus())).count());
        vo.setCancelledInterview((int) allInterviews.stream()
                .filter(i -> InterviewEntity.STATUS_CANCELLED.equals(i.getStatus())).count());

        // 热门岗位
        vo.setHotPosts(recruitPostService.getHotList(5));

        return R.ok(vo);
    }

    @GetMapping("/post")
    @Operation(summary = "获取招聘信息统计")
    public R<Map<String, Object>> postStatistics(
            @Parameter(description = "开始日期") @RequestParam(required = false) String startDate,
            @Parameter(description = "结束日期") @RequestParam(required = false) String endDate) {
        Map<String, Object> stats = new HashMap<>();
        List<RecruitPostEntity> posts = recruitPostService.page(
                new org.flowengine.admin.application.recruit.dto.RecruitPostQueryDTO()).getRecords();
        stats.put("total", posts.size());
        stats.put("recruiting", posts.stream()
                .filter(p -> RecruitPostEntity.STATUS_RECRUITING.equals(p.getStatus())).count());
        stats.put("full", posts.stream()
                .filter(p -> RecruitPostEntity.STATUS_FULL.equals(p.getStatus())).count());
        stats.put("offline", posts.stream()
                .filter(p -> RecruitPostEntity.STATUS_OFFLINE.equals(p.getStatus())).count());
        return R.ok(stats);
    }

    @GetMapping("/resume")
    @Operation(summary = "获取简历统计")
    public R<Map<String, Object>> resumeStatistics() {
        return R.ok(resumeService.getStatistics());
    }

    @GetMapping("/interview")
    @Operation(summary = "获取面试安排统计")
    public R<Map<String, Object>> interviewStatistics() {
        Map<String, Object> stats = new HashMap<>();
        List<InterviewEntity> interviews = interviewService.page(
                new org.flowengine.admin.application.recruit.dto.InterviewQueryDTO()).getRecords();
        stats.put("total", interviews.size());
        stats.put("pending", interviews.stream()
                .filter(i -> InterviewEntity.STATUS_PENDING.equals(i.getStatus())).count());
        stats.put("passed", interviews.stream()
                .filter(i -> InterviewEntity.STATUS_PASSED.equals(i.getStatus())).count());
        stats.put("rejected", interviews.stream()
                .filter(i -> InterviewEntity.STATUS_REJECTED.equals(i.getStatus())).count());
        stats.put("cancelled", interviews.stream()
                .filter(i -> InterviewEntity.STATUS_CANCELLED.equals(i.getStatus())).count());
        return R.ok(stats);
    }
}
