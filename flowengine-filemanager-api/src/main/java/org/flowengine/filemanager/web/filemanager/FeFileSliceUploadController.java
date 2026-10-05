package org.flowengine.filemanager.web.filemanager;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.security.FileSecurityValidator;
import org.flowengine.common.core.utils.SecurityPathUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.dto.FeFileSliceInitDTO;
import org.flowengine.filemanager.application.filemanager.service.FeFileManagerEnhancedService;
import org.flowengine.filemanager.application.filemanager.service.FeFileSliceMergeService;
import org.flowengine.filemanager.application.filemanager.service.FeSliceUploadService;
import org.flowengine.filemanager.domain.service.filemanager.FileStorage;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/**
 * 20260330-分片上传 Controller
 * 
 * 高性能设计：
 * 1. 限流注解保护初始化接口（方法级）
 * 2. 分片并行上传支持
 * 3. 异步合并任务
 */
@Slf4j
@RestController
@RequestMapping("/fe/file/slice")
public class FeFileSliceUploadController {

    private final FeFileManagerEnhancedService enhancedService;
    private final FeFileSliceMergeService mergeService;
    private final FeSliceUploadService sliceUploadService;
    // 20261005-chenweihua：文件存储端口，分片落盘/删除统一走存储抽象
    private final FileStorage fileStorage;

    public FeFileSliceUploadController(FeFileManagerEnhancedService enhancedService,
                                    FeFileSliceMergeService mergeService,
                                    FeSliceUploadService sliceUploadService,
                                    FileStorage fileStorage) {
        this.enhancedService = enhancedService;
        this.mergeService = mergeService;
        this.sliceUploadService = sliceUploadService;
        this.fileStorage = fileStorage;
    }

    private static final String SLICE_UPLOAD_DIR = "/tmp/flowengine/slices";

    /**
     * ✅ 20260604-100%对齐：初始化分片上传
     * 使用 FeSliceUploadService 进行初始化，数据保存在Redis
     * j系统路径：/fe/file/slice/init
     */
    @PostMapping("/init")
    public R<FeSliceUploadService.SliceInitResult> initUpload(@RequestBody FeFileSliceInitDTO dto) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            // ✅ 20260604-已对齐：使用 FeSliceUploadService 进行初始化，保持与 merge 一致
            FeSliceUploadService.SliceInitResult result = sliceUploadService.initSliceUpload(
                dto.getFileName(),
                dto.getFileSize(),
                dto.getFileHash(),
                dto.getParentId(),
                userId,
                dto.getSliceSize() != null ? dto.getSliceSize().intValue() : null,
                dto.getFileSuffix(),
                dto.getFileType()
            );
            return R.ok(result);
        } catch (Exception e) {
            log.error("初始化分片上传失败", e);
            return R.fail("初始化失败: " + e.getMessage());
        }
    }

    /**
     * ✅ 20260604-100%对齐：秒传验证接口
     * 通过MD5判断文件是否已存在，实现秒传功能
     * j系统路径：/fe/file/slice/quick-upload/check
     */
    @GetMapping("/quick-upload/check")
    public R<FeSliceUploadService.QuickUploadResult> checkQuickUpload(
            @RequestParam String fileName,
            @RequestParam Long fileSize,
            @RequestParam String fileMd5,
            @RequestParam(required = false) Long parentId) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            FeSliceUploadService.QuickUploadResult result = 
                sliceUploadService.checkQuickUpload(fileName, fileSize, fileMd5, parentId, userId);
            return R.ok(result);
        } catch (Exception e) {
            log.error("秒传验证失败", e);
            return R.fail("秒传验证失败: " + e.getMessage());
        }
    }

    /**
     * 20260330-获取已上传分片列表
     */
    @GetMapping("/uploaded")
    public R<List<Integer>> getUploadedSlices(@RequestParam String uploadId) {
        try {
            List<Integer> uploaded = enhancedService.getUploadedSlices(uploadId);
            return R.ok(uploaded);
        } catch (Exception e) {
            log.error("获取已上传分片失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 20260330-上传分片
     */
    @PostMapping("/upload")
    public R<Void> uploadSlice(@RequestParam("file") MultipartFile file,
                              @RequestParam String uploadId,
                              @RequestParam Integer sliceIndex,
                              @RequestParam(required = false) String sliceHash) {
        try {
            // ⚠️ 安全验证：检查分片文件类型
            FileSecurityValidator.ValidationResult validation = FileSecurityValidator.validate(file);
            if (!validation.isValid()) {
                log.warn("[分片上传] 安全验证失败: {}, filename={}",
                    validation.getMessage(), validation.getOriginalName());
                return R.fail(validation.getMessage());
            }

            fileStorage.ensureDir(SLICE_UPLOAD_DIR);
            // 安全加固（Semgrep CUSTOM_INJECTION-2）：uploadId 白名单校验，阻断 ../ 逃逸临时分片目录
            SecurityPathUtils.validateSegment(uploadId, "uploadId");
            String fileName = uploadId + "_" + sliceIndex;
            String slicePath = SLICE_UPLOAD_DIR + "/" + fileName;
            try (InputStream sliceIn = file.getInputStream()) {
                fileStorage.write(sliceIn, slicePath);
            }
            enhancedService.saveSliceInfo(uploadId, sliceIndex, slicePath, sliceHash);
            log.info("[分片上传] 成功: uploadId={}, sliceIndex={}, filename={}",
                uploadId, sliceIndex, validation.getOriginalName());
            return R.ok();
        } catch (Exception e) {
            log.error("上传分片失败: uploadId={}, sliceIndex={}", uploadId, sliceIndex, e);
            return R.fail("上传失败: " + e.getMessage());
        }
    }

    /**
     * ✅ 20260604-100%对齐：合并分片
     * 返回 {id, filePath} 结构与前端保持一致
     */
    @PostMapping("/merge")
    public R<FeSliceUploadService.MergeResult> mergeSlices(@RequestParam String uploadId,
                                @RequestParam(required = false) Long parentId) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            String userName = LoginHelper.getUsername();
            // ✅ 20260604-已对齐：使用 FeSliceUploadService 进行合并，返回完整结果
            FeSliceUploadService.MergeResult result = sliceUploadService.mergeSlices(uploadId, parentId, userId);
            if (!result.success) {
                return R.fail(result.message);
            }
            return R.ok(result);
        } catch (Exception e) {
            log.error("合并分片失败: uploadId={}", uploadId, e);
            return R.fail("合并失败: " + e.getMessage());
        }
    }

    /**
     * 20260330-取消上传
     */
    @PostMapping("/cancel")
    public R<Void> cancelUpload(@RequestParam String uploadId) {
        try {
            List<Map<String, Object>> slices = enhancedService.getMergeInfoList(uploadId);
            if (slices != null) {
                for (Map<String, Object> slice : slices) {
                    String slicePath = (String) slice.get("slicePath");
                    if (slicePath != null && fileStorage.exists(slicePath)) {
                        fileStorage.delete(slicePath);
                    }
                }
            }
            return R.ok();
        } catch (Exception e) {
            log.error("取消上传失败: uploadId={}", uploadId, e);
            return R.fail("取消失败: " + e.getMessage());
        }
    }
}
