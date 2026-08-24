package org.flowengine.admin.web.home.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.home.dto.FileDTO;
import org.flowengine.admin.application.home.dto.FileListQuery;
import org.flowengine.admin.application.home.dto.FileUploadResponse;
import org.flowengine.admin.application.home.service.HomeDashboardAppService;
import org.flowengine.common.result.R;
import org.flowengine.common.result.PageResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * 文件管理REST API
 * 提供文件列表、上传、下载等功能
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/fe/file")
@Tag(name = "文件管理", description = "文件列表、上传、下载")
public class FileController {

    private final HomeDashboardAppService homeDashboardAppService;

    /**
     * 获取文件列表
     */
    @GetMapping("/list")
    @Operation(summary = "获取文件列表", description = "获取分享给我的文件列表或我分享的文件列表")
    public R<PageResult<FileDTO>> list(FileListQuery query) {
        log.info("获取文件列表: type={}, pageNum={}, pageSize={}",
                query.getType(), query.getPageNum(), query.getPageSize());
        PageResult<FileDTO> result = homeDashboardAppService.listFiles(query);
        return R.ok(result);
    }

    /**
     * 上传文件
     */
    @PostMapping("/upload")
    @Operation(summary = "上传文件", description = "上传普通文件或分享文件")
    public R<FileUploadResponse> upload(
            @Parameter(description = "文件") @RequestParam("file") MultipartFile file,
            @Parameter(description = "文件类型: normal=普通文件, shared=分享文件") @RequestParam(value = "type", defaultValue = "normal") String type) {
        log.info("上传文件: fileName={}, size={}, type={}",
                file.getOriginalFilename(), file.getSize(), type);
        FileUploadResponse response = homeDashboardAppService.uploadFile(file, type);
        return R.ok("上传成功", response);
    }

    /**
     * 下载文件
     */
    @GetMapping("/download/{id}")
    @Operation(summary = "下载文件", description = "根据文件ID下载文件")
    public void download(
            @Parameter(description = "文件ID") @PathVariable("id") String id,
            HttpServletResponse response) {
        log.info("下载文件: fileId={}", id);
        homeDashboardAppService.downloadFile(id, response);
    }
}
