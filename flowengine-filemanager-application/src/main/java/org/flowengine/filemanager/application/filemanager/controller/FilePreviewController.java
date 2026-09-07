package org.flowengine.filemanager.application.filemanager.controller;

import lombok.RequiredArgsConstructor;
import org.flowengine.filemanager.application.filemanager.preview.FilePreviewService;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.*;

/**
 * 文件预览控制器
 * 
 * 开发时间：2026-09-07
 * 作者：chenweihua
 * 职责：提供文件预览API接口
 */
@RestController
@RequestMapping("/file/preview")
@RequiredArgsConstructor
public class FilePreviewController {

    private final FilePreviewService filePreviewService;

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
