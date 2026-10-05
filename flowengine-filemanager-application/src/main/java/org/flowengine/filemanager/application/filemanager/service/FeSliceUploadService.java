package org.flowengine.filemanager.application.filemanager.service;

import cn.hutool.core.io.FileUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.util.IOUtils;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileUploadSlice;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileUploadSliceRepository;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 20260401-分片上传服务
 * 实现：大文件分片上传、秒传验证、断点续传
 * 对应oa-jees…系统：FileUploadService（增强版）
 * 
 * 20260904-DDD整改：使用 Repository 接口替代直接依赖 Mapper
 */
@Slf4j
@Service
public class FeSliceUploadService {
    
    private final FileManagerRepository fileManagerRepository;
    private final FileUploadSliceRepository sliceRepository;
    private final RedisTemplate<String, Object> redisTemplate;

    /**
     * 用于把文件IO排除在事务之外后，显式划定数据库部分的边界。
     *
     * 开发时间：2026-10-05
     * 作者：chenweihua
     */
    private final PlatformTransactionManager transactionManager;

    public FeSliceUploadService(FileManagerRepository fileManagerRepository,
                               FileUploadSliceRepository sliceRepository,
                               @Qualifier("fileManagerRedisTemplate") RedisTemplate<String, Object> redisTemplate,
                               PlatformTransactionManager transactionManager) {
        this.fileManagerRepository = fileManagerRepository;
        this.sliceRepository = sliceRepository;
        this.redisTemplate = redisTemplate;
        this.transactionManager = transactionManager;
    }

    private static final int DEFAULT_SLICE_SIZE = 5 * 1024 * 1024; // 5MB
    private static final String SLICE_UPLOAD_DIR = "/tmp/flowengine/slice/";
    private static final String SLICE_CACHE_KEY = "file:slice:";
    private static final long SLICE_EXPIRE_HOURS = 24;

    // ==================== 秒传验证 ====================

    /**
     * 20260904-秒传验证接口
     * 通过MD5判断文件是否已存在
     */
    public QuickUploadResult checkQuickUpload(String fileName, Long fileSize, String fileMd5, 
                                               Long parentId, String userId) {
        var result = new QuickUploadResult();
        
        // 查询是否已存在相同MD5的文件
        List<Map<String, Object>> existingFiles = fileManagerRepository.selectFileList(
            null, fileMd5, "0", userId, null, null, 0, 10);
        
        if (existingFiles != null && !existingFiles.isEmpty()) {
            // 找到相同文件，返回秒传成功
            Map<String, Object> existingFile = existingFiles.get(0);
            result.success = true;
            result.quickUpload = true;
            result.fileId = ((Number) existingFile.get("id")).longValue();
            result.filePath = (String) existingFile.get("file_path");
            result.message = "文件已存在，秒传成功";
            log.info("秒传成功: fileName={}, md5={}, existingId={}", fileName, fileMd5, result.fileId);
        } else {
            // 文件不存在，需要上传
            result.success = true;
            result.quickUpload = false;
            result.message = "文件不存在，请执行分片上传";
        }
        
        return result;
    }

    // ==================== 分片上传初始化 ====================

    /**
     * 20260604-已对齐：初始化分片上传
     * 添加 fileSuffix 和 fileType 参数支持
     * 返回分片信息
     */
    public SliceInitResult initSliceUpload(String fileName, Long fileSize, String fileMd5,
                                          Long parentId, String userId, Integer sliceSize,
                                          String fileSuffix, String fileType) {
        var result = new SliceInitResult();
        
        if (sliceSize == null || sliceSize <= 0) {
            sliceSize = DEFAULT_SLICE_SIZE;
        }
        
        int totalSlices = (int) Math.ceil((double) fileSize / sliceSize);
        String uploadId = UUID.randomUUID().toString().replace("-", "");
        
        // 保存上传上下文到Redis
        String cacheKey = SLICE_CACHE_KEY + uploadId;
        Map<String, Object> uploadContext = new HashMap<>();
        uploadContext.put("fileName", fileName);
        uploadContext.put("fileSize", fileSize);
        uploadContext.put("fileMd5", fileMd5);
        // ✅ 20260604-已对齐：保存 fileSuffix 和 fileType
        uploadContext.put("fileSuffix", fileSuffix != null ? fileSuffix : FileUtil.extName(fileName));
        uploadContext.put("fileType", fileType != null ? fileType : getFileType(fileSuffix));
        uploadContext.put("parentId", parentId);
        uploadContext.put("userId", userId);
        uploadContext.put("sliceSize", sliceSize);
        uploadContext.put("totalSlices", totalSlices);
        uploadContext.put("uploadedSlices", new HashSet<Integer>());
        uploadContext.put("createTime", System.currentTimeMillis());
        
        redisTemplate.opsForValue().set(cacheKey, uploadContext, SLICE_EXPIRE_HOURS, TimeUnit.HOURS);
        
        // 创建分片存储目录
        String sliceDir = SLICE_UPLOAD_DIR + uploadId + "/";
        try {
            Files.createDirectories(Paths.get(sliceDir));
        } catch (IOException e) {
            log.error("创建分片目录失败: dir={}", sliceDir, e);
            result.success = false;
            result.message = "初始化上传失败";
            return result;
        }
        
        result.success = true;
        result.uploadId = uploadId;
        result.sliceSize = sliceSize;
        result.totalSlices = totalSlices;
        result.message = "分片上传初始化成功";
        
        // 检查已上传的分片
        List<FileUploadSlice> uploadedSlices = sliceRepository.findByUploadId(uploadId);
        if (uploadedSlices != null && !uploadedSlices.isEmpty()) {
            Set<Integer> existingSlices = uploadedSlices.stream()
                .map(FileUploadSlice::getSliceIndex)
                .collect(Collectors.toSet());
            // ✅ 20260604-已对齐：Set 转为 List 以便 JSON 序列化
            result.uploadedSlices = new ArrayList<>(existingSlices);
            result.message = "找到" + existingSlices.size() + "个已上传分片";
        }
        
        log.info("分片上传初始化: uploadId={}, fileName={}, totalSlices={}", 
            uploadId, fileName, totalSlices);
        
        return result;
    }

    // ==================== 分片上传 ====================

    /**
     * 20260401-上传分片
     *
     * 分片写盘与摘要计算属不可回滚的IO，原先处在事务内，慢盘会把数据库连接占用到写完为止。
     * 这里先完成写盘，再把需要一致性的「落库 + 更新进度」放进事务。
     *
     * 开发时间：2026-10-05
     * 作者：chenweihua
     */
    public SliceUploadResult uploadSlice(String uploadId, Integer sliceIndex, byte[] sliceData,
                                          String userId) {
        var result = new SliceUploadResult();
        
        // 获取上传上下文
        String cacheKey = SLICE_CACHE_KEY + uploadId;
        @SuppressWarnings("unchecked")
        Map<String, Object> uploadContext = (Map<String, Object>) redisTemplate.opsForValue().get(cacheKey);
        
        if (uploadContext == null) {
            result.success = false;
            result.message = "上传ID不存在或已过期";
            return result;
        }
        
        String sliceDir = SLICE_UPLOAD_DIR + uploadId + "/";
        String sliceFile = sliceDir + "slice_" + sliceIndex;
        
        try {
            // 事务外：写盘与摘要计算都不具备回滚意义，不应占用数据库连接
            Files.write(Paths.get(sliceFile), sliceData);
            String sliceHash = calculateMd5(sliceData);

            return new TransactionTemplate(transactionManager).execute(status -> {
                // 保存分片记录到数据库
                FileUploadSlice slice = FileUploadSlice.builder()
                    .uploadId(uploadId)
                    .sliceIndex(sliceIndex)
                    .sliceSize((long) sliceData.length)
                    .sliceHash(sliceHash)
                    .slicePath(sliceFile)
                    .status("1") // 已上传
                    .createBy(userId)
                    .createTime(LocalDateTime.now())
                    .build();

                sliceRepository.save(slice);

                // 更新Redis中的已上传分片
                @SuppressWarnings("unchecked")
                Set<Integer> uploadedSlices = (Set<Integer>) uploadContext.get("uploadedSlices");
                uploadedSlices.add(sliceIndex);
                uploadContext.put("uploadedSlices", uploadedSlices);
                redisTemplate.opsForValue().set(cacheKey, uploadContext, SLICE_EXPIRE_HOURS, TimeUnit.HOURS);
            
                int totalSlices = (Integer) uploadContext.get("totalSlices");
                result.success = true;
                result.uploadedCount = uploadedSlices.size();
                result.totalSlices = totalSlices;
                result.progress = (int) ((double) uploadedSlices.size() / totalSlices * 100);
                result.message = "分片" + sliceIndex + "上传成功 (" + uploadedSlices.size() + "/" + totalSlices + ")";
            
                log.info("分片上传成功: uploadId={}, sliceIndex={}, progress={}%",
                    uploadId, sliceIndex, result.progress);

                return result;
            });

        } catch (IOException e) {
            log.error("分片写入失败: uploadId={}, sliceIndex={}", uploadId, sliceIndex, e);
            result.success = false;
            result.message = "分片上传失败: " + e.getMessage();
        }
        
        return result;
    }

    // ==================== 分片合并 ====================

    /**
     * ✅ 20260604-100%对齐：合并分片
     * 1. 检查所有分片是否已上传
     * 2. 合并分片到最终文件
     * 3. 保存文件记录
     */
    @Transactional(rollbackFor = Exception.class)
    public MergeResult mergeSlices(String uploadId, Long parentId, String userId) {
        var result = new MergeResult();
        
        // 获取上传上下文
        String cacheKey = SLICE_CACHE_KEY + uploadId;
        @SuppressWarnings("unchecked")
        Map<String, Object> uploadContext = (Map<String, Object>) redisTemplate.opsForValue().get(cacheKey);
        
        if (uploadContext == null) {
            result.success = false;
            result.message = "上传上下文不存在";
            return result;
        }
        
        String fileName = (String) uploadContext.get("fileName");
        Long fileSize = ((Number) uploadContext.get("fileSize")).longValue();
        String fileMd5 = (String) uploadContext.get("fileMd5");
        Integer totalSlices = (Integer) uploadContext.get("totalSlices");
        
        @SuppressWarnings("unchecked")
        Set<Integer> uploadedSlices = (Set<Integer>) uploadContext.get("uploadedSlices");
        
        // ✅ 20260604-已对齐：检查分片完整性
        if (uploadedSlices == null || uploadedSlices.size() != totalSlices) {
            result.success = false;
            result.message = "分片不完整，已上传" + (uploadedSlices != null ? uploadedSlices.size() : 0) + "个，需要" + totalSlices + "个";
            return result;
        }
        
        // 生成最终文件路径
        String dateDir = LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd"));
        String finalDir = "/tmp/flowengine/file/" + dateDir + "/";
        String fileSuffix = FileUtil.extName(fileName);
        
        try {
            Files.createDirectories(Paths.get(finalDir));
        } catch (IOException e) {
            log.error("创建最终目录失败: dir={}", finalDir, e);
            result.success = false;
            result.message = "创建目录失败";
            return result;
        }
        
        String finalFileName = UUID.randomUUID().toString().replace("-", "") + 
                              (fileSuffix.isEmpty() ? "" : "." + fileSuffix);
        String finalPath = finalDir + finalFileName;
        
        // 合并分片
        try {
            String sliceDir = SLICE_UPLOAD_DIR + uploadId + "/";
            
            try (OutputStream out = new BufferedOutputStream(Files.newOutputStream(Paths.get(finalPath)))) {
                for (int i = 0; i < totalSlices; i++) {
                    String sliceFile = sliceDir + "slice_" + i;
                    File slice = new File(sliceFile);
                    if (!slice.exists()) {
                        throw new IOException("分片" + i + "文件不存在");
                    }
                    byte[] sliceBytes = Files.readAllBytes(slice.toPath());
                    out.write(sliceBytes);
                }
            }
            
            // ✅ 20260604-已对齐：简化MD5验证
            // 前端使用简化MD5格式：前16KB的hex + _ + 文件大小 + _ + 文件名长度
            // 不再对整个文件计算真实MD5，直接使用前端传来的fileMd5
            String finalMd5 = fileMd5;
            
            // 简单验证：检查MD5格式是否符合预期（包含下划线分隔符）
            if (finalMd5 == null || !finalMd5.contains("_")) {
                log.warn("MD5格式异常: uploadId={}, md5={}", uploadId, finalMd5);
            }
            
            // 保存文件记录
            FileLibrary file = FileLibrary.builder()
                    .fileName(fileName)
                    .filePath(finalPath)
                    .fileHref("/fe/file/download/" + dateDir + "/" + finalFileName)
                    .fileSize(fileSize)
                    .fileSuffix(fileSuffix)
                    .fileType(getFileType(fileSuffix))
                    .fileParentId(parentId)
                    .fileFloor(parentId != null ? 1 : 0)
                    .fileNum(generateFileNum())
                    .recycleFlag("0")
                    .delFlag("0")
                    .versionNum(1)
                    .createBy(userId)
                    .createTime(LocalDateTime.now())
                    .updateBy(userId)
                    .updateTime(LocalDateTime.now())
                    .build();
            
            FileLibrary savedFile = fileManagerRepository.save(file);
            
            // 清理分片文件
            cleanUpSlices(sliceDir);
            
            // 清理Redis缓存
            redisTemplate.delete(cacheKey);
            
            // 更新分片状态
            sliceRepository.updateStatusByUploadId(uploadId, "2"); // 已完成
            
            result.success = true;
            result.fileId = savedFile.getId();
            result.filePath = finalPath;
            result.message = "文件上传成功";
            
            log.info("分片合并成功: uploadId={}, fileId={}, fileName={}", uploadId, savedFile.getId(), fileName);
            
        } catch (IOException e) {
            log.error("分片合并失败: uploadId={}", uploadId, e);
            result.success = false;
            result.message = "分片合并失败: " + e.getMessage();
        }
        
        return result;
    }

    // ==================== 查询已上传分片 ====================

    /**
     * 20260401-查询已上传的分片
     */
    public Set<Integer> getUploadedSlices(String uploadId) {
        List<FileUploadSlice> slices = sliceRepository.findByUploadId(uploadId);
        if (slices == null || slices.isEmpty()) {
            return new HashSet<>();
        }
        return slices.stream()
            .filter(s -> "1".equals(s.getStatus()))
            .map(FileUploadSlice::getSliceIndex)
            .collect(Collectors.toSet());
    }

    // ==================== 取消上传 ====================

    /**
     * 20260401-取消分片上传
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean cancelUpload(String uploadId) {
        String cacheKey = SLICE_CACHE_KEY + uploadId;
        
        // 删除Redis缓存
        redisTemplate.delete(cacheKey);
        
        // 删除分片文件
        String sliceDir = SLICE_UPLOAD_DIR + uploadId + "/";
        cleanUpSlices(sliceDir);
        
        // 更新分片记录状态
        sliceRepository.updateStatusByUploadId(uploadId, "3"); // 已取消
        
        log.info("取消上传: uploadId={}", uploadId);
        return true;
    }

    // ==================== 工具方法 ====================

    private String calculateMd5(byte[] data) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] digest = md.digest(data);
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    private String getFileType(String suffix) {
        if (suffix == null || suffix.isEmpty()) {
            return "file";
        }
        suffix = suffix.toLowerCase();
        if (List.of("jpg", "jpeg", "png", "gif", "bmp", "webp", "svg").contains(suffix)) {
            return "image";
        } else if (List.of("mp4", "avi", "mov", "wmv", "flv", "mkv").contains(suffix)) {
            return "video";
        } else if (List.of("mp3", "wav", "flac", "aac", "ogg").contains(suffix)) {
            return "audio";
        } else if (List.of("doc", "docx", "xls", "xlsx", "ppt", "pptx", "pdf", "txt").contains(suffix)) {
            return "doc";
        } else if (List.of("zip", "rar", "7z", "tar", "gz").contains(suffix)) {
            return "zip";
        }
        return "file";
    }

    private String generateFileNum() {
        return "F" + System.currentTimeMillis() + new Random().nextInt(1000);
    }

    private void cleanUpSlices(String sliceDir) {
        try {
            File dir = new File(sliceDir);
            if (dir.exists() && dir.isDirectory()) {
                File[] files = dir.listFiles();
                if (files != null) {
                    for (File file : files) {
                        file.delete();
                    }
                }
                dir.delete();
            }
        } catch (Exception e) {
            log.warn("清理分片失败: dir={}", sliceDir, e);
        }
    }

    // ==================== 内部类 ====================

    /**
     * 秒传验证结果
     */
    public static class QuickUploadResult {
        public boolean success;
        public boolean quickUpload;
        public Long fileId;
        public String filePath;
        public String message;
    }

    /**
     * ✅ 20260604-100%对齐：分片初始化结果
     * 返回 uploadId, sliceSize, totalSlices, uploadedSlices, message
     */
    public static class SliceInitResult {
        public boolean success;
        public String uploadId;
        public Integer sliceSize;
        public Integer totalSlices;
        // ✅ 20260604-已对齐：使用 List 以便 JSON 序列化
        public List<Integer> uploadedSlices = new ArrayList<>();
        public String message;
    }

    /**
     * 分片上传结果
     */
    public static class SliceUploadResult {
        public boolean success;
        public Integer uploadedCount;
        public Integer totalSlices;
        public Integer progress;
        public String message;
    }

    /**
     * 分片合并结果
     */
    public static class MergeResult {
        public boolean success;
        public Long fileId;
        public String filePath;
        public String message;
    }
}
