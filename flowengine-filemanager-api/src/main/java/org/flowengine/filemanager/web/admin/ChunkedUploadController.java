package org.flowengine.filemanager.web.admin;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.utils.FileStorageUtils;
import org.flowengine.common.core.utils.SecurityPathUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.service.FeFileOperationService;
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

    // 存储上传的分片信息 - 使用ConcurrentHashMap保证线程安全
    private static final Map<String, Set<Integer>> UPLOAD_CHUNKS_INFO = new ConcurrentHashMap<>();
    private static final Map<String, Long> UPLOAD_START_TIME = new ConcurrentHashMap<>();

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
            File dir = new File(uploadDir);
            if (!dir.exists()) {
                boolean created = dir.mkdirs();
                if (!created) {
                    log.error("[分片上传] 创建临时目录失败: {}", uploadDir);
                    return R.fail("创建临时目录失败");
                }
            }

            // 保存分片
            String chunkFileName = chunkIndex + "_" + fileName;
            File chunkFile = new File(uploadDir + chunkFileName);

            // 检查分片是否已存在
            if (chunkFile.exists()) {
                log.info("[分片上传] 分片已存在，跳过: chunkIndex={}", chunkIndex);
            } else {
                chunk.transferTo(chunkFile);
                log.info("[分片上传] 分片保存成功: chunkIndex={}, size={}", chunkIndex, chunkFile.length());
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
            String saveDir = FileStorageUtils.ensureDirectory(FileStorageUtils.MODULE_FILEMANAGER);
            // 安全加固（Semgrep CUSTOM_INJECTION-2）：fileHash 与 fileName 白名单校验，
            // 阻断 ../ 逃逸临时分片目录与最终保存目录（与 uploadChunk 校验保持一致）。
            SecurityPathUtils.validateSegment(fileHash, "fileHash");
            SecurityPathUtils.validateSegment(fileName, "fileName");
            String savePath = Paths.get(saveDir, fileName).toString();

            log.info("[分片上传] 合并分片参数: fileHash={}, fileName={}, totalChunks={}, parentId={}",
                fileHash, fileName, totalChunks, parentId);
            for (int i = 0; i < totalChunks; i++) {
                File chunkFile = new File(uploadDir + i + "_" + fileName);
                if (!chunkFile.exists()) {
                    log.error("[分片上传] 分片缺失: chunkIndex={}", i);
                    return R.fail("分片缺失: " + i);
                }
            }

            // 合并分片
            log.info("[分片上传] 开始合并文件到: {}", savePath);
            try (FileOutputStream fos = new FileOutputStream(savePath)) {
                for (int i = 0; i < totalChunks; i++) {
                    File chunkFile = new File(uploadDir + i + "_" + fileName);
                    try (FileInputStream fis = new FileInputStream(chunkFile)) {
                        byte[] buffer = new byte[8192];
                        int bytesRead;
                        while ((bytesRead = fis.read(buffer)) != -1) {
                            fos.write(buffer, 0, bytesRead);
                        }
                    }
                }
            }

            log.info("[分片上传] 文件合并完成: {}", savePath);

            // 清理临时分片
            cleanupChunks(fileHash, fileName, totalChunks);

            // 计算文件信息
            File mergedFile = new File(savePath);
            if (!mergedFile.exists()) {
                log.error("[分片上传] 合并后的文件不存在: {}", savePath);
                return R.fail("合并后的文件不存在");
            }

            String suffix = extractSuffix(fileName);
            String fileType = guessFileType(suffix);
            String fileHref = "/" + FileStorageUtils.buildRelativePath(FileStorageUtils.MODULE_FILEMANAGER, fileName).replace(" ", "%20");

            // 持久化文件记录
            String userId = String.valueOf(LoginHelper.getUserId());
            String userName = LoginHelper.getUsername();
            Long parentIdLong = parentId != null && !parentId.isEmpty() ? Long.parseLong(parentId) : null;
            Long fileId = operationService.saveUploadedFile(
                fileName, mergedFile.length(), fileType, suffix,
                fileHref, savePath, parentIdLong, userId, userName
            );

            // 清理上传记录
            UPLOAD_CHUNKS_INFO.remove(fileHash);
            // 20261001-audit: 先取开始时间再清记录 —— 原写法先 remove 再 getOrDefault，uploadTime 恒为 0
            long uploadStart = UPLOAD_START_TIME.getOrDefault(fileHash, System.currentTimeMillis());
            UPLOAD_START_TIME.remove(fileHash);

            long uploadTime = System.currentTimeMillis() - uploadStart;

            log.info("[分片上传] 文件上传完成: fileId={}, fileName={}, fileSize={}, uploadTime={}ms",
                fileId, fileName, mergedFile.length(), uploadTime);

            Map<String, Object> result = new HashMap<>();
            result.put("id", fileId);
            result.put("fileName", fileName);
            result.put("fileSize", mergedFile.length());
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
                File chunkFile = new File(uploadDir + i + "_" + fileName);
                if (chunkFile.exists()) {
                    boolean deleted = chunkFile.delete();
                    if (!deleted) {
                        log.warn("[分片上传] 删除分片文件失败: {}", chunkFile.getPath());
                    }
                }
            }
            // 删除临时目录
            File dir = new File(uploadDir);
            if (dir.exists()) {
                boolean deleted = dir.delete();
                if (!deleted) {
                    log.warn("[分片上传] 删除临时目录失败: {}", uploadDir);
                }
            }
        } catch (Exception e) {
            log.error("[分片上传] 清理分片文件失败", e);
        }
    }

    /**
     * 提取文件后缀
     */
    private String extractSuffix(String filename) {
        if (filename != null && filename.contains(".")) {
            return filename.substring(filename.lastIndexOf(".") + 1).toLowerCase();
        }
        return "";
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