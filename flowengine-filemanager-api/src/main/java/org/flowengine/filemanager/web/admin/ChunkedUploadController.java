package org.flowengine.filemanager.web.admin;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.security.FileSecurityValidator;
import org.flowengine.common.core.utils.FileStorageUtils;
import org.flowengine.common.core.utils.SecurityPathUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.service.FeFileOperationService;
import org.flowengine.filemanager.domain.service.filemanager.FileStorage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 分片上传控制器
 * 支持断点续传、秒传、分片上传等功能
 * 增强版本：提高稳定性、性能和错误处理
 */
@Slf4j
@RestController
@RequestMapping("/admin/file_upload")
public class ChunkedUploadController {

    @Autowired
    private FeFileOperationService operationService;

    // 20261005-chenweihua：文件存储端口，分片临时目录与合并后落盘统一走存储抽象
    @Autowired
    private FileStorage fileStorage;

    // 存储上传的分片信息 - 使用ConcurrentHashMap保证线程安全
    private static final Map<String, Set<Integer>> UPLOAD_CHUNKS_INFO = new ConcurrentHashMap<>();
    private static final Map<String, Long> UPLOAD_START_TIME = new ConcurrentHashMap<>();

    // 20261016-chenweihua-安全加固常量
    /** 合并分片数上界：totalChunks 直接取自请求体，原实现未设上界，极端值会让合并循环长时间空转。 */
    private static final int MAX_MERGE_CHUNKS = 10000;
    /** 合并结果大小上界（与 FileSecurityValidator.DEFAULT_MAX_REQUEST_SIZE 对齐），写超即中断并删除半成品。 */
    private static final long MAX_MERGED_FILE_SIZE = FileSecurityValidator.DEFAULT_MAX_REQUEST_SIZE;

    /**
     * 检查文件是否存在（秒传）
     * POST /admin/file_upload/check-exists
     */
    @PostMapping("/check-exists")
    public R<Map<String, Object>> checkFileExists(
            @RequestBody Map<String, Object> params) {
        try {
            String fileHash = (String) params.get("fileHash");
            String fileName = (String) params.get("fileName");
            
            log.info("[分片上传] 检查文件是否存在: fileHash={}, fileName={}", fileHash, fileName);

            // 检查数据库中是否已存在相同hash的文件
            // 这里需要实现具体的数据库查询逻辑
            // 暂时返回不存在，可以后续集成实际的数据库查询
            Map<String, Object> result = new HashMap<>();
            result.put("exists", false);
            return R.ok(result);
        } catch (Exception e) {
            log.error("[分片上传] 检查文件存在性失败", e);
            return R.fail("检查文件存在性失败: " + e.getMessage());
        }
    }

    /**
     * 检查断点续传
     * POST /admin/file_upload/check-resume
     */
    @PostMapping("/check-resume")
    public R<Map<String, Object>> checkResume(
            @RequestBody Map<String, Object> params) {
        try {
            String fileHash = (String) params.get("fileHash");
            String fileName = (String) params.get("fileName");
            
            log.info("[分片上传] 检查断点续传: fileHash={}, fileName={}", fileHash, fileName);

            // 检查已上传的分片
            Set<Integer> uploadedChunks = UPLOAD_CHUNKS_INFO.get(fileHash);
            Map<String, Object> result = new HashMap<>();

            if (uploadedChunks != null && !uploadedChunks.isEmpty()) {
                result.put("uploadedChunks", new ArrayList<>(uploadedChunks));
                log.info("[分片上传] 找到已上传分片: {} 个", uploadedChunks.size());
            } else {
                result.put("uploadedChunks", new ArrayList<>());
            }

            return R.ok(result);
        } catch (Exception e) {
            log.error("[分片上传] 检查断点续传失败", e);
            return R.fail("检查断点续传失败: " + e.getMessage());
        }
    }

    /**
     * 上传分片
     * POST /admin/file_upload/chunk
     */
    @PostMapping("/chunk")
    public R<Map<String, Object>> uploadChunk(
            @RequestParam("chunk") MultipartFile chunk,
            @RequestParam("chunkIndex") int chunkIndex,
            @RequestParam("chunkTotal") int chunkTotal,
            @RequestParam("fileHash") String fileHash,
            @RequestParam("fileName") String fileName,
            @RequestParam("fileSize") long fileSize,
            @RequestParam(value = "fileType", defaultValue = "application/octet-stream") String fileType) {
        try {
            log.info("[分片上传] 上传分片: chunkIndex={}, chunkTotal={}, fileHash={}, fileName={}",
                chunkIndex, chunkTotal, fileHash, fileName);

            // 验证分片
            if (chunk.isEmpty()) {
                log.warn("[分片上传] 分片数据为空: chunkIndex={}", chunkIndex);
                return R.fail("分片数据为空");
            }

            // 安全加固（Semgrep CUSTOM_INJECTION-2）：fileHash 与 fileName 白名单校验，阻断 ../ 逃逸
            SecurityPathUtils.validateSegment(fileHash, "fileHash");
            SecurityPathUtils.validateSegment(fileName, "fileName");

            // 记录上传开始时间
            UPLOAD_START_TIME.putIfAbsent(fileHash, System.currentTimeMillis());

            // 确保上传目录存在
            String uploadDir = FileStorageUtils.getBasePath() + "temp/" + fileHash + "/";
            fileStorage.ensureDir(uploadDir);

            // 保存分片
            String chunkFileName = chunkIndex + "_" + fileName;
            String chunkPath = uploadDir + chunkFileName;

            // 检查分片是否已存在
            if (fileStorage.exists(chunkPath)) {
                log.info("[分片上传] 分片已存在，跳过: chunkIndex={}", chunkIndex);
            } else {
                try (InputStream chunkIn = chunk.getInputStream()) {
                    fileStorage.write(chunkIn, chunkPath);
                }
                log.info("[分片上传] 分片保存成功: chunkIndex={}, size={}", chunkIndex, fileStorage.size(chunkPath));
            }

            // 记录已上传的分片
            UPLOAD_CHUNKS_INFO.computeIfAbsent(fileHash, k -> ConcurrentHashMap.newKeySet()).add(chunkIndex);

            Map<String, Object> result = new HashMap<>();
            result.put("chunkIndex", chunkIndex);
            result.put("uploaded", true);
            result.put("uploadedChunks", UPLOAD_CHUNKS_INFO.get(fileHash).size());
            return R.ok(result);
        } catch (Exception e) {
            log.error("[分片上传] 分片上传失败: chunkIndex={}", chunkIndex, e);
            return R.fail("分片上传失败: " + e.getMessage());
        }
    }

    /**
     * 合并分片
     * POST /admin/file_upload/merge
     */
    @PostMapping("/merge")
    public R<Map<String, Object>> mergeChunks(
            @RequestBody Map<String, Object> params) {
        try {
            String fileHash = (String) params.get("fileHash");
            String fileName = (String) params.get("fileName");
            int totalChunks = (Integer) params.get("totalChunks");
            String parentId = (String) params.get("parentId");

            String uploadDir = FileStorageUtils.getBasePath() + "temp/" + fileHash + "/";
            String saveDir = fileStorage.ensureDirectory(FileStorage.MODULE_FILEMANAGER);
            // 安全加固（Semgrep CUSTOM_INJECTION-2）：fileHash 与 fileName 白名单校验，
            // 阻断 ../ 逃逸临时分片目录与最终保存目录（与 uploadChunk 校验保持一致）。
            SecurityPathUtils.validateSegment(fileHash, "fileHash");
            SecurityPathUtils.validateSegment(fileName, "fileName");

            // 20261016-chenweihua-安全加固：合并前的类型/规模/落盘名校验。
            // ① 原先 extension 完全没校验：FileSecurityValidator 只在有 MultipartFile 的入口生效，
            //    分片上传把文件拆成 N 个小片即绕过了全部文件名/魔数校验，合并时又直接按原始
            //    fileName 落盘 —— 既能落 exe/sh/jsp/php 当恶意载荷，也能往匿名可读目录里
            //    落一个 html 形成存储型 XSS。
            // ② totalChunks 未设上界。
            // ③ 落盘名不再使用客户端可控的 fileName（避免覆盖他人文件、避免磁盘上出现可控文件名）。
            if (totalChunks <= 0 || totalChunks > MAX_MERGE_CHUNKS) {
                log.warn("[分片上传] 分片数量不合法: fileHash={}, totalChunks={}", fileHash, totalChunks);
                return R.fail("分片数量不合法");
            }
            String suffix = extractSuffix(fileName);
            if (suffix.isEmpty()) {
                return R.fail("文件名必须包含扩展名");
            }
            String normalizedSuffix = suffix.toLowerCase(Locale.ROOT);
            if (FileSecurityValidator.isForbiddenExtension(normalizedSuffix)
                    || FileSecurityValidator.XSS_CAPABLE_EXTENSIONS.contains(normalizedSuffix)) {
                log.warn("[分片上传] 拒绝合并不允许的文件类型: fileHash={}, suffix={}", fileHash, normalizedSuffix);
                return R.fail("不允许上传该类型的文件: ." + normalizedSuffix);
            }
            // 数据库里仍保存用户原始文件名（展示用），物理落盘改用服务端生成的名称
            String storedName = UUID.randomUUID() + "." + normalizedSuffix;
            String savePath = Paths.get(saveDir, storedName).toString();

            log.info("[分片上传] 合并分片参数: fileHash={}, fileName={}, totalChunks={}, parentId={}",
                fileHash, fileName, totalChunks, parentId);
            for (int i = 0; i < totalChunks; i++) {
                if (!fileStorage.exists(uploadDir + i + "_" + fileName)) {
                    log.error("[分片上传] 分片缺失: chunkIndex={}", i);
                    return R.fail("分片缺失: " + i);
                }
            }

            // 合并分片（写超 MAX_MERGED_FILE_SIZE 立即中断并删除半成品，避免磁盘被写满）
            log.info("[分片上传] 开始合并文件到: {}", savePath);
            long written = 0L;
            try (OutputStream fos = fileStorage.openOutputStream(savePath)) {
                for (int i = 0; i < totalChunks; i++) {
                    try (InputStream fis = fileStorage.open(uploadDir + i + "_" + fileName)) {
                        byte[] buffer = new byte[8192];
                        int bytesRead;
                        while ((bytesRead = fis.read(buffer)) != -1) {
                            written += bytesRead;
                            if (written > MAX_MERGED_FILE_SIZE) {
                                throw new IllegalStateException("合并后文件超过大小上限");
                            }
                            fos.write(buffer, 0, bytesRead);
                        }
                    }
                }
            } catch (Exception e) {
                fileStorage.delete(savePath);
                throw e;
            }

            log.info("[分片上传] 文件合并完成: {}", savePath);

            // 清理临时分片
            cleanupChunks(fileHash, fileName, totalChunks);

            // 计算文件信息
            if (!fileStorage.exists(savePath)) {
                log.error("[分片上传] 合并后的文件不存在: {}", savePath);
                return R.fail("合并后的文件不存在");
            }
            long mergedLength = fileStorage.size(savePath);

            String fileType = guessFileType(normalizedSuffix);
            String fileHref = "/" + fileStorage.buildRelativePath(FileStorage.MODULE_FILEMANAGER, storedName).replace(" ", "%20");

            // 持久化文件记录
            String userId = LoginHelper.getUserIdStr();
            String userName = LoginHelper.getUsername();
            Long parentIdLong = parentId != null && !parentId.isEmpty() ? Long.parseLong(parentId) : null;
            Long fileId = operationService.saveUploadedFile(
                fileName, mergedLength, fileType, suffix,
                fileHref, savePath, parentIdLong, userId, userName
            );

            // 清理上传记录
            UPLOAD_CHUNKS_INFO.remove(fileHash);
            // 20261001-audit: 先取开始时间再清记录 —— 原写法先 remove 再 getOrDefault，uploadTime 恒为 0
            long uploadStart = UPLOAD_START_TIME.getOrDefault(fileHash, System.currentTimeMillis());
            UPLOAD_START_TIME.remove(fileHash);

            long uploadTime = System.currentTimeMillis() - uploadStart;

            log.info("[分片上传] 文件上传完成: fileId={}, fileName={}, fileSize={}, uploadTime={}ms",
                fileId, fileName, mergedLength, uploadTime);

            Map<String, Object> result = new HashMap<>();
            result.put("id", fileId);
            result.put("fileName", fileName);
            result.put("fileSize", mergedLength);
            result.put("fileType", fileType);
            result.put("fileHref", fileHref);
            return R.ok(result);
        } catch (Exception e) {
            log.error("[分片上传] 合并分片失败", e);
            return R.fail("合并分片失败: " + e.getMessage());
        }
    }

    /**
     * 清理分片文件
     */
    private void cleanupChunks(String fileHash, String fileName, int totalChunks) {
        try {
            String uploadDir = FileStorageUtils.getBasePath() + "temp/" + fileHash + "/";
            for (int i = 0; i < totalChunks; i++) {
                String chunkPath = uploadDir + i + "_" + fileName;
                if (fileStorage.exists(chunkPath) && !fileStorage.delete(chunkPath)) {
                    log.warn("[分片上传] 删除分片文件失败: {}", chunkPath);
                }
            }
            // 删除临时目录
            if (fileStorage.exists(uploadDir) && !fileStorage.delete(uploadDir)) {
                log.warn("[分片上传] 删除临时目录失败: {}", uploadDir);
            }
        } catch (Exception e) {
            log.error("[分片上传] 清理分片文件失败", e);
        }
    }

    /**
     * 提取文件后缀
     *
     * <p>20261018-chenweihua-安全整改（L-4）：收敛到公共实现，
     * 原私有副本取最后一个 {@code .} 之后的全部字符且不校验字符集，
     * {@code a.sh/p} 会得到后缀 {@code sh/p}。</p>
     */
    private String extractSuffix(String filename) {
        return FileSecurityValidator.extractSuffix(filename);
    }

    /**
     * 猜测文件类型
     */
    private String guessFileType(String suffix) {
        return switch (suffix.toLowerCase()) {
            case "folder" -> "folder";
            case "jpg", "jpeg", "png", "gif", "bmp", "webp", "svg" -> "image";
            case "mp4", "avi", "mov", "wmv", "flv", "mkv", "webm" -> "video";
            case "mp3", "wav", "flac", "aac", "ogg", "wma" -> "audio";
            case "pdf" -> "pdf";
            case "doc", "docx" -> "word";
            case "xls", "xlsx" -> "excel";
            case "ppt", "pptx" -> "ppt";
            case "txt", "md", "json", "xml", "yaml", "yml" -> "text";
            case "zip", "rar", "7z", "tar", "gz" -> "zip";
            default -> "other";
        };
    }
}