package org.flowengine.oaproject.controller.task;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import jakarta.validation.Valid;
import org.flowengine.common.core.domain.R;
import org.flowengine.oaproject.task.application.dto.OaTaskFileVersionCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskFileVersionVO;
import org.flowengine.oaproject.task.application.service.OaTaskFileVersionService;
import org.flowengine.oaproject.task.common.constant.OaTaskConstants;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 任务文件版本Controller（B-P3-05）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@RestController
@RequestMapping("/oa/task/file-version")
@Validated
public class OaTaskFileVersionController extends OaTaskBaseController {

    private final OaTaskFileVersionService fileVersionService;

    public OaTaskFileVersionController(OaTaskFileVersionService fileVersionService) {
        this.fileVersionService = fileVersionService;
    }

    /**
     * 新增文件版本（自动递增版本号）。
     */
    @PostMapping("/create")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_FILE_VERSION)
    @SaCheckPermission("task:file-version:add")
    public R<Long> create(@RequestBody @Valid OaTaskFileVersionCreateDTO dto) {
        return R.ok(fileVersionService.add(dto, getCurrentUserId()));
    }

    /**
     * 历史版本列表（倒序，最新在前）。
     */
    @GetMapping("/list")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_FILE_VERSION)
    public R<List<OaTaskFileVersionVO>> list(@RequestParam Long taskId,
                                             @RequestParam(required = false) Long attachmentId) {
        return R.ok(fileVersionService.list(taskId, attachmentId));
    }

    /**
     * 最新版本（回溯/预览首页）。
     */
    @GetMapping("/latest")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_FILE_VERSION)
    public R<OaTaskFileVersionVO> latest(@RequestParam Long taskId,
                                         @RequestParam(required = false) Long attachmentId) {
        return R.ok(fileVersionService.latest(taskId, attachmentId));
    }

    /**
     * 删除版本记录。
     */
    @DeleteMapping("/delete/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_FILE_VERSION)
    @SaCheckPermission("task:file-version:remove")
    public R<Void> delete(@PathVariable Long id) {
        fileVersionService.delete(id);
        return R.ok();
    }

    }