package org.flowengine.workflow.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.service.AttachmentService;
import org.flowengine.workflow.application.workflow.vo.AttachmentVO;
import org.flowengine.common.result.R;
import org.flowengine.workflow.application.workflow.vo.AttachmentPermissionVO;
import org.flowengine.workflow.web.support.CurrentUser;
import org.flowengine.common.core.utils.FlowEngineFileUploadUtils;
import org.flowengine.common.core.utils.FileStorageUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping({"/workflow/attachment", "/workflow/workflow/form/attachment"})
@Tag(name = "附件管理控制器", description = "流程附件相关接口")
public class AttachmentController {

    private final AttachmentService attachmentService;

    @Value("${flowengine.file.access-url:/files}")
    private String fileAccessUrl;

    @GetMapping("/list")
    @Operation(summary = "获取附件列表", description = "根据实例ID获取附件列表")
    @SaCheckPermission("workflow:attachment:query")
    public R<List<AttachmentVO>> getAttachments(
            @Parameter(description = "实例ID") @RequestParam String instId) {
        return R.ok(attachmentService.getAttachmentsByInstId(instId));
    }

    @GetMapping("/step-list")
    @Operation(summary = "获取步骤附件", description = "根据步骤ID获取附件")
    @SaCheckPermission("workflow:attachment:query")
    public R<List<AttachmentVO>> getAttachmentsByStep(
            @Parameter(description = "步骤ID") @RequestParam String stepId) {
        return R.ok(attachmentService.getAttachmentsByStepId(stepId));
    }

    /**
     * 上传流程附件
     * 20260729-对齐 doc/FILE_UPLOAD_GUIDE.md：
     *   - 物理文件改走 FlowEngineFileUploadUtils 统一工具类
     *   - 必须带 module 参数（默认 workflow，可在 controller 上额外补 module，详见 customUploadAttachment）
     *   - 元数据存 attachment 表 fileUrl（relativePath），下载时由 getDownloadUrl 拼接 fileAccessUrl 前缀
     */
    @PostMapping("/upload")
    @Operation(summary = "登记附件", description = "登记流程附件（文件已由统一上传入口上传）")
    @SaCheckPermission("workflow:attachment:upload")
    public R<AttachmentVO> uploadAttachment(
            @Parameter(description = "实例ID") @RequestParam String instId,
            @Parameter(description = "步骤ID") @RequestParam(required = false) String stepId,
            @Parameter(description = "原始文件名") @RequestParam String fileName,
            @Parameter(description = "统一上传入口返回的 fileHref") @RequestParam String fileHref,
            @Parameter(description = "文件大小（字节）") @RequestParam(required = false, defaultValue = "0") Long fileSize) {
        return R.ok(uploadAndPersist(instId, stepId, fileName, fileHref, fileSize, "workflow"));
    }

    /**
     * 20260729-新增：自定义模块上传，用于业务方把附件归到专属模块（如 form / common）。
     */
    @PostMapping("/uploadWithModule")
    @Operation(summary = "登记附件-指定模块", description = "与 /upload 一致但允许指定 module")
    @SaCheckPermission("workflow:attachment:upload")
    public R<AttachmentVO> uploadAttachmentWithModule(
            @Parameter(description = "实例ID") @RequestParam String instId,
            @Parameter(description = "步骤ID") @RequestParam(required = false) String stepId,
            @Parameter(description = "模块") @RequestParam(value = "module", defaultValue = "workflow") String module,
            @Parameter(description = "原始文件名") @RequestParam String fileName,
            @Parameter(description = "统一上传入口返回的 fileHref") @RequestParam String fileHref,
            @Parameter(description = "文件大小（字节）") @RequestParam(required = false, defaultValue = "0") Long fileSize) {
        return R.ok(uploadAndPersist(instId, stepId, fileName, fileHref, fileSize, module));
    }

    /**
     * 内部辅助：登记元数据。
     * 20261123-chenweihua：字节流已由统一入口 {@code /admin/file_upload/direct} 写盘，
     * 本方法不再接收 MultipartFile，只校验 fileHref 归属并落 attachment 表。
     * 事务一致性：metadata 入库失败时删除已写盘文件，避免"孤儿文件"。
     */
    private AttachmentVO uploadAndPersist(String instId, String stepId, String fileName, String fileHref,
                                          Long fileSize, String module) {
        log.info("[AttachmentController] uploadAndPersist: instId={}, stepId={}, module={}, name={}, href={}",
                instId, stepId, module, fileName, fileHref);

        // 1. fileHref 必须是统一入口产出、且落在该模块目录下的相对路径
        String relPath = FileStorageUtils.requireValidHref(fileHref, module);

        // 20261018-chenweihua：上传人身份只认登录态（与 addattach 的 N-05 加固口径一致），
        // 不再硬编码 "system"，否则审计链失真且上传者删除分支永远匹配不到本人。
        String loginName = CurrentUser.id();
        String userName = org.flowengine.common.satoken.utils.LoginHelper.getUsername();

        // 2. 元数据入库（如果失败，删除已写盘文件）
        try {
            return attachmentService.uploadAttachment(
                instId, null, stepId,
                fileName,
                relPath, // 业务表存相对路径（前端展示拼上 fileAccessUrl）
                fileSize == null ? 0L : fileSize,
                loginName, userName
            );
        } catch (RuntimeException ex) {
            log.error("[AttachmentController] 元数据入库失败，回滚物理文件: relPath={}", relPath, ex);
            try {
                java.nio.file.Files.deleteIfExists(
                    java.nio.file.Paths.get(FileStorageUtils.getBasePath() + relPath)
                );
            } catch (IOException ioe) {
                log.warn("[AttachmentController] 清理孤儿文件失败: {}", relPath, ioe);
            }
            throw ex;
        }
    }

    @DeleteMapping("/{fileId}")
    @Operation(summary = "删除附件", description = "删除指定的附件")
    @SaCheckPermission("workflow:attachment:delete")
    public R<String> deleteAttachment(
            @Parameter(description = "文件ID") @PathVariable String fileId) {
        attachmentService.deleteAttachment(fileId);
        return new R<>(R.SUCCESS_CODE, "success", "删除成功");
    }

    @PostMapping("/batch-delete")
    @Operation(summary = "批量删除附件", description = "批量删除指定的附件")
    @SaCheckPermission("workflow:attachment:delete")
    public R<String> batchDeleteAttachments(
            @Parameter(description = "文件ID列表") @RequestBody List<String> fileIds) {
        log.info("批量删除附件: count={}", fileIds.size());
        for (String fileId : fileIds) {
            attachmentService.deleteAttachment(fileId);
        }
        return new R<>(R.SUCCESS_CODE, "success", "批量删除成功");
    }

    @GetMapping("/{fileId}/download-url")
    @Operation(summary = "获取附件下载URL", description = "获取附件的下载链接")
    @SaCheckPermission("workflow:attachment:query")
    public R<String> getDownloadUrl(
            @Parameter(description = "文件ID") @PathVariable String fileId) {
        AttachmentVO attachment = attachmentService.getAttachmentByFileId(fileId);
        if (attachment == null || attachment.getFileUrl() == null) {
            return R.<String>fail("附件不存在");
        }
        String downloadUrl = fileAccessUrl + "/" + attachment.getFileUrl();
        return new R<>(R.SUCCESS_CODE, "success", downloadUrl);
    }

    @GetMapping("/{fileId}/permission")
    @Operation(summary = "获取附件权限", description = "获取当前用户对附件的操作权限")
    @SaCheckPermission(value = {"workflow:attachment:query", "workflow:admin"})
    public R<AttachmentPermissionVO> getPermission(
            @Parameter(description = "文件ID") @PathVariable String fileId) {
        return R.ok(attachmentService.getPermission(fileId));
    }

    @DeleteMapping("/by-path")
    @Operation(summary = "按路径删除附件")
    @SaCheckPermission("workflow:attachment:delete")
    public R<Void> deleteByPath(
            @Parameter(description = "文件路径") @RequestParam String path) {
        log.info("按路径删除附件");
        attachmentService.deleteByPath(path);
        return R.ok();
    }
}
