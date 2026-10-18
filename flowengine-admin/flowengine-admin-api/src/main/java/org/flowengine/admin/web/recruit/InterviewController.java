package org.flowengine.admin.web.recruit;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.metadata.IPage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.recruit.dto.InterviewQueryDTO;
import org.flowengine.admin.application.recruit.dto.InterviewSaveDTO;
import org.flowengine.admin.application.recruit.service.InterviewService;
import org.flowengine.admin.domain.model.recruit.entity.InterviewEntity;
import org.flowengine.common.core.domain.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 招聘管理REST API - 面试安排
 *
 * @author 陈伟华
 * <p>
 * 20261017-安全整改（F-10）：补 recruit:interview:* 权限码，改为 HR 权限可控。
 */
@Slf4j
@RestController("feInterviewController")
@RequiredArgsConstructor
@RequestMapping("/fe/oa/recruit/interview")
@Tag(name = "招聘管理 - 面试安排", description = "面试安排管理相关接口")
public class InterviewController {

    private final InterviewService interviewService;

    @SaCheckPermission("recruit:interview:query")
    @GetMapping("/list")
    @Operation(summary = "获取面试安排列表")
    public R<IPage<InterviewEntity>> list(InterviewQueryDTO query) {
        IPage<InterviewEntity> page = interviewService.page(query);
        return R.ok(page);
    }

    @SaCheckPermission("recruit:interview:query")
    @GetMapping("/{id}")
    @Operation(summary = "获取面试安排详情")
    public R<InterviewEntity> detail(
            @Parameter(description = "面试安排ID") @PathVariable Long id) {
        InterviewEntity interview = interviewService.getById(id);
        return R.ok(interview);
    }

    @SaCheckPermission("recruit:interview:add")
    @PostMapping
    @Operation(summary = "新增面试安排")
    public R<InterviewEntity> create(@Validated @RequestBody InterviewSaveDTO dto) {
        InterviewEntity interview = interviewService.create(dto);
        return R.ok(interview);
    }

    @SaCheckPermission("recruit:interview:edit")
    @PutMapping
    @Operation(summary = "更新面试安排")
    public R<InterviewEntity> update(@Validated @RequestBody InterviewSaveDTO dto) {
        InterviewEntity interview = interviewService.update(dto);
        return R.ok(interview);
    }

    @SaCheckPermission("recruit:interview:remove")
    @DeleteMapping("/{id}")
    @Operation(summary = "删除面试安排")
    public R<Void> delete(
            @Parameter(description = "面试安排ID") @PathVariable Long id) {
        interviewService.delete(id);
        return R.ok();
    }

    @SaCheckPermission("recruit:interview:query")
    @GetMapping("/resume/{resumeId}")
    @Operation(summary = "根据简历ID获取面试安排")
    public R<List<InterviewEntity>> listByResumeId(
            @Parameter(description = "简历ID") @PathVariable Long resumeId) {
        List<InterviewEntity> list = interviewService.getByResumeId(resumeId);
        return R.ok(list);
    }

    @SaCheckPermission("recruit:interview:query")
    @GetMapping("/interviewer/{interviewerId}")
    @Operation(summary = "根据面试官ID获取面试安排")
    public R<List<InterviewEntity>> listByInterviewerId(
            @Parameter(description = "面试官ID") @PathVariable Long interviewerId) {
        List<InterviewEntity> list = interviewService.getByInterviewerId(interviewerId);
        return R.ok(list);
    }

    @SaCheckPermission("recruit:interview:query")
    @GetMapping("/pending")
    @Operation(summary = "获取待面试安排")
    public R<List<InterviewEntity>> pendingList() {
        List<InterviewEntity> list = interviewService.getPendingList();
        return R.ok(list);
    }

    @SaCheckPermission("recruit:interview:edit")
    @PutMapping("/{id}/result")
    @Operation(summary = "更新面试结果")
    public R<Void> updateResult(
            @Parameter(description = "面试安排ID") @PathVariable Long id,
            @Parameter(description = "状态") @RequestParam String status,
            @Parameter(description = "面试结果") @RequestParam(required = false) String result) {
        interviewService.updateResult(id, status, result);
        return R.ok();
    }
}
