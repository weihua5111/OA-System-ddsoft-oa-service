package org.flowengine.filemanager.web.filemanager;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.security.FileSecurityValidator;
import org.flowengine.common.core.utils.SecurityPathUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.dto.FeFileSliceInitDTO;
import org.flowengine.filemanager.application.filemanager.service.FeSliceUploadService;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.*;

/**
 * 20260330-分片上传 Controller
 *
 * 高性能设计：
 * 1. 限流注解保护初始化接口（方法级）
 * 2. 分片并行上传支持
 * 3. 异步合并任务
 *
 * 20261115-chenweihua：P0-03 上传链路收敛——init/upload/uploaded/merge/cancel 全部委托
 * FeSliceUploadService（Redis 上下文 + DB 分片 + 统一分片目录），不再经由 EnhancedService
 * 写到与 merge 不一致的目录。前端 chunkedUpload.ts 同步切到本组端点。
 */
@Slf4j
@RestController
@RequestMapping("/fe/file/slice")
public class FeFileSliceUploadController {

    private final FeSliceUploadService sliceUploadService;

    public FeFileSliceUploadController(FeSliceUploadService sliceUploadService) {
        this.sliceUploadService = sliceUploadService;
    }

    /**
     * ✅ 20260604-100%对齐：初始化分片上传
     * 使用 FeSliceUploadService 进行初始化，数据保存在Redis
     * j系统路径：/fe/file/slice/init
     */
    @PostMapping("/init")
    public R<FeSliceUploadService.SliceInitResult> initUpload(@RequestBody FeFileSliceInitDTO dto) {
        try {
            String userId = LoginHelper.getUserIdStr();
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
            String userId = LoginHelper.getUserIdStr();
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
     * 20261115-chenweihua：P0-03 委托 FeSliceUploadService（Redis Set 原子读 + DB 回退），
     * 与 init/upload/merge 同一套分片目录与进度口径
     */
    @GetMapping("/uploaded")
    public R<List<Integer>> getUploadedSlices(@RequestParam String uploadId) {
        try {
            SecurityPathUtils.validateSegment(uploadId, "uploadId");
            Set<Integer> uploaded = sliceUploadService.getUploadedSlices(uploadId);
            return R.ok(new ArrayList<>(uploaded));
        } catch (Exception e) {
            log.error("获取已上传分片失败: uploadId={}", uploadId, e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 20260330-上传分片
     * 20261115-chenweihua：P0-03 原实现把分片写到 /tmp/flowengine/slices/{uploadId}_{index}，
     * 而 merge 从 {tmpdir}/flowengine/slice/{uploadId}/slice_{index} 读 —— 目录与命名都不一致，
     * 合并永远找不到分片（整条 fe/file/slice 链路因此从未真正可用）。
     * 现统一委托 FeSliceUploadService.uploadSlice：写盘 + Redis Set 进度 + DB 落库一处完成。
     */
    @PostMapping("/upload")
    public R<FeSliceUploadService.SliceUploadResult> uploadSlice(@RequestParam("file") MultipartFile file,
                              @RequestParam String uploadId,
                              @RequestParam Integer sliceIndex,
                              @RequestParam(required = false) String sliceHash) {
        try {
            // 20261126-chenweihua：修复分片上传必然失败——原实现对每个分片做整文件安全校验
            // （FileSecurityValidator.validate）。分片是前端切出的匿名 Blob（multipart 文件名
            // 为 "blob"，无扩展名），必然命中「文件必须包含扩展名」，所有分片上传全部失败；
            // 即便给分片补上原始文件名，非首片字节与文件头不符，魔数校验同样会误杀。
            // 文件类型安全由三处保证，分片层无须也无法重复整文件校验：
            // ① 前端 assertUploadableFile 在切片前按原始文件名拦截可执行/脚本文件；
            // ② 本端点 uploadId 白名单校验 + service 层上传会话归属校验；
            // ③ mergeSlices 按 Redis 上下文中的原始文件名拦截禁止扩展名/XSS 扩展名。
            // 分片层只做「数据非空 + 单片大小上限」两项检查。
            if (file.isEmpty()) {
                return R.fail("分片数据为空");
            }
            if (file.getSize() > FileSecurityValidator.DEFAULT_MAX_REQUEST_SIZE) {
                return R.fail("分片大小超过上限");
            }
            // 安全加固（Semgrep CUSTOM_INJECTION-2）：uploadId 白名单校验，阻断 ../ 逃逸临时分片目录
            SecurityPathUtils.validateSegment(uploadId, "uploadId");
            String userId = LoginHelper.getUserIdStr();
            FeSliceUploadService.SliceUploadResult result =
                sliceUploadService.uploadSlice(uploadId, sliceIndex, file.getBytes(), userId);
            if (!result.success) {
                return R.fail(result.message);
            }
            return R.ok(result);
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
            String userId = LoginHelper.getUserIdStr();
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
     * 20261115-chenweihua：P0-03 委托 FeSliceUploadService.cancelUpload（清理正确的分片目录 + Redis + DB），
     * 并带归属校验
     */
    @PostMapping("/cancel")
    public R<Void> cancelUpload(@RequestParam String uploadId) {
        try {
            SecurityPathUtils.validateSegment(uploadId, "uploadId");
            String userId = LoginHelper.getUserIdStr();
            boolean cancelled = sliceUploadService.cancelUpload(uploadId, userId);
            if (!cancelled) {
                return R.fail("无权取消该上传任务");
            }
            return R.ok();
        } catch (Exception e) {
            log.error("取消上传失败: uploadId={}", uploadId, e);
            return R.fail("取消失败: " + e.getMessage());
        }
    }
}
