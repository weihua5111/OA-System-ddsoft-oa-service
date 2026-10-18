package org.flowengine.admin.web.recruit;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.recruit.dto.ResumeAuditDTO;
import org.flowengine.admin.application.recruit.dto.ResumeQueryDTO;
import org.flowengine.admin.application.recruit.dto.ResumeSaveDTO;
import org.flowengine.admin.application.recruit.service.ResumeService;
import org.flowengine.admin.domain.model.recruit.entity.ResumeEntity;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 招聘管理REST API - 简历管理
 *
 * @author 陈伟华
 * <p>
 * 20261017-安全整改（F-08）：HR 侧接口补 recruit:resume:* 权限码；
 * detail/update/delete 允许"本人投递"或持权限者访问，杜绝任意登录用户读写删他人简历。
 */
@Slf4j
@RestController("feResumeController")
@RequiredArgsConstructor
@RequestMapping("/fe/oa/recruit/resume")
@Tag(name = "招聘管理 - 简历管理", description = "简历管理相关接口")
public class ResumeController {

    private final ResumeService resumeService;

    @SaCheckPermission("recruit:resume:query")
    @GetMapping("/list")
    @Operation(summary = "获取简历列表")
    public R<IPage<ResumeEntity>> list(ResumeQueryDTO query) {
        IPage<ResumeEntity> page = resumeService.page(query);
        return R.ok(page);
    }

    @GetMapping("/my")
    @Operation(summary = "获取我的投递记录")
    public R<IPage<ResumeEntity>> myList(ResumeQueryDTO query) {
        IPage<ResumeEntity> page = resumeService.getMyPage(query);
        return R.ok(page);
    }

    @GetMapping("/{id}")
    @Operation(summary = "获取简历详情")
    public R<ResumeEntity> detail(
            @Parameter(description = "简历ID") @PathVariable Long id) {
        ResumeEntity resume = resumeService.getById(id);
        if (resume == null) {
            return R.ok(null);
        }
        Long me = LoginHelper.getUserId();
        boolean owner = me != null && me.equals(resume.getUserId());
        if (!owner && !StpUtil.hasPermission("recruit:resume:query")) {
            throw new ServiceException("无权查看该简历");
        }
        return R.ok(resume);
    }

    @PostMapping
    @Operation(summary = "提交简历")
    public R<ResumeEntity> create(@Validated @RequestBody ResumeSaveDTO dto) {
        ResumeEntity resume = resumeService.create(dto);
        return R.ok(resume);
    }

    @PutMapping
    @Operation(summary = "更新简历")
    public R<ResumeEntity> update(@Validated @RequestBody ResumeSaveDTO dto) {
        ResumeEntity resume = resumeService.update(dto);
        return R.ok(resume);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除简历")
    public R<Void> delete(
            @Parameter(description = "简历ID") @PathVariable Long id) {
        resumeService.delete(id);
        return R.ok();
    }

    @SaCheckPermission("recruit:resume:audit")
    @PutMapping("/{id}/audit")
    @Operation(summary = "审核简历")
    public R<Void> audit(
            @Parameter(description = "简历ID") @PathVariable Long id,
            @Validated @RequestBody ResumeAuditDTO dto) {
        resumeService.audit(id, dto);
        return R.ok();
    }

    @PutMapping("/{id}/cancel")
    @Operation(summary = "取消投递")
    public R<Void> cancel(
            @Parameter(description = "简历ID") @PathVariable Long id) {
        resumeService.cancel(id);
        return R.ok();
    }

    @SaCheckPermission("recruit:resume:query")
    @GetMapping("/statistics")
    @Operation(summary = "获取简历统计")
    public R<Map<String, Object>> statistics() {
        Map<String, Object> stats = resumeService.getStatistics();
        return R.ok(stats);
    }

    @SaCheckPermission("recruit:resume:query")
    @GetMapping("/post/{postId}")
    @Operation(summary = "根据岗位ID获取简历列表")
    public R<List<ResumeEntity>> listByPostId(
            @Parameter(description = "岗位ID") @PathVariable Long postId) {
        List<ResumeEntity> list = resumeService.getByPostId(postId);
        return R.ok(list);
    }
}
