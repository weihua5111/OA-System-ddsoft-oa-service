package org.flowengine.filemanager.application.filemanager.controller;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.filemanager.application.filemanager.preview.FilePreviewService;
import org.flowengine.filemanager.application.filemanager.preview.KkFileViewService;
import org.springframework.web.bind.annotation.*;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 文件预览控制器
 *
 * 开发时间：2026-09-07
 * 作者：chenweihua
 * 职责：提供文件预览API；对外暴露后台已知的 kk 可用性，供前端跳过死服务。
 */
@RestController
@RequestMapping("/file/preview")
@RequiredArgsConstructor
@SaCheckLogin
public class FilePreviewController {

    private final FilePreviewService filePreviewService;
    private final KkFileViewService kkFileViewService;

    /**
     * 后台已知的 kkFileView 状态（读缓存，不让前端直连 kk 探活）
     */
    @GetMapping("/status/kk")
    public R<?> getKkStatus() {
        return R.ok(kkFileViewService.getStatusSnapshot());
    }

    /**
     * 获取文件预览URL
     *
     * @param fileId 文件ID
     * @return 预览结果
     */
    @GetMapping("/{fileId}")
    public R<FilePreviewService.PreviewResult> getPreviewUrl(@PathVariable Long fileId) {
        FilePreviewService.PreviewResult result = filePreviewService.getPreviewUrl(fileId);
        if (result.isSuccess()) {
            return R.ok(result);
        } else {
            return R.fail(result.getMessage());
        }
    }
}
