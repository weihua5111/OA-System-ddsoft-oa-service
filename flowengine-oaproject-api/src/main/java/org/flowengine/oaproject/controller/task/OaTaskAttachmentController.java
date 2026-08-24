package org.flowengine.oaproject.controller.task;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import jakarta.validation.Valid;
import org.flowengine.common.core.domain.R;
import org.flowengine.oaproject.task.application.dto.*;
import org.flowengine.oaproject.task.application.service.OaTaskAttachmentService;
import org.flowengine.oaproject.task.application.service.OaTaskCheckItemService;
import org.flowengine.oaproject.task.application.service.OaTaskReportService;
import org.flowengine.oaproject.task.common.constant.OaTaskConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * OA任务附件Controller
 *
 * @author 陈伟华
 * @since JDK 25
 */
@RestController
@RequestMapping("/oa/task/attachment")
@Validated
public class OaTaskAttachmentController extends OaTaskBaseController {

    private static final Logger log = LoggerFactory.getLogger(OaTaskAttachmentController.class);

    private final OaTaskAttachmentService attachmentService;

    public OaTaskAttachmentController(OaTaskAttachmentService attachmentService) {
        this.attachmentService = attachmentService;
    }

    /**
     * 获取附件列表
     */
    @GetMapping("/list/{taskId}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    public R<?> getAttachmentList(@PathVariable Long taskId) {
        List<OaTaskAttachmentVO> attachments = attachmentService.getAttachmentList(taskId);
        return R.ok(attachments);
    }

    /**
     * 上传附件
     */
    @PostMapping("/upload")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:attachment:add")
    public R<?> uploadAttachment(@RequestBody @Valid OaTaskAttachmentCreateDTO dto) {
        long start = System.currentTimeMillis();
        Long userId = getCurrentUserId();
        String userName = getCurrentUserUserName();

        Long id = attachmentService.uploadAttachment(dto, userId, userName);
        log.info("[Performance] Attachment uploaded, id={}, cost={}ms", id, System.currentTimeMillis() - start);
        return R.ok(id);
    }

    /**
     * 删除附件
     */
    @DeleteMapping("/delete/{taskId}/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:attachment:remove")
    public R<?> deleteAttachment(@PathVariable Long taskId, @PathVariable Long id) {
        attachmentService.deleteAttachment(id, taskId, getCurrentUserId());
        return R.ok();
    }

    /**
     * 批量删除附件
     */
    @DeleteMapping("/delete/batch/{taskId}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:attachment:remove")
    public R<?> batchDeleteAttachments(@PathVariable Long taskId, @RequestBody List<Long> ids) {
        attachmentService.batchDeleteAttachments(ids, taskId, getCurrentUserId());
        return R.ok();
    }

    /**
     * 获取下载链接
     */
    @GetMapping("/download/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    public R<?> getDownloadUrl(@PathVariable Long id) {
        String url = attachmentService.getDownloadUrl(id);
        return R.ok(url);
    }
}
