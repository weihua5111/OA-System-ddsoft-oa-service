package org.flowengine.filemanager.application.filemanager.service;

import cn.hutool.core.io.FileUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.util.IOUtils;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.security.FileSecurityValidator;
import org.flowengine.filemanager.application.filemanager.helper.FileOperationHelper;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileAuth;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileUploadSlice;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileAuthRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileUploadSliceRepository;
import org.flowengine.filemanager.domain.service.filemanager.FileStorage;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.*;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.security.SecureRandom;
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
    /** 20261115-chenweihua：P0-11 上传目标目录归属/新建权限校验 */
    private final FileAuthRepository authRepository;

    /**
     * 用于把文件IO排除在事务之外后，显式划定数据库部分的边界。
     *
     * 开发时间：2026-10-05
     * 作者：chenweihua
     */
    private final PlatformTransactionManager transactionManager;
    // 20261005-chenweihua：文件存储端口，分片写盘/合并/清理统一走存储抽象
    private final FileStorage fileStorage;
    // 20261005-陈伟华：层级/父路径推导，避免在本类重复硬编码层级规则
    private final FileOperationHelper fileOperationHelper;
    /** 20261114-chenweihua：上传完成后异步生成文档首屏封面 */
    private final FeFileCoverService fileCoverService;
    /** 20261115-chenweihua：P1-03 上传落库前校验存储配额 */
    private final FileQuotaService fileQuotaService;
    /** 20261115-chenweihua：P1-08 合并后物理去重（内容寻址+引用计数） */
    private final StorageDedupService storageDedupService;
    /** 20261115-chenweihua：P2-04 上传合并后 DLP 敏感检测 */
    private final DlpScanService dlpScanService;

    public FeSliceUploadService(FileManagerRepository fileManagerRepository,
                               FileUploadSliceRepository sliceRepository,
                               @Qualifier("fileManagerRedisTemplate") RedisTemplate<String, Object> redisTemplate,
                               PlatformTransactionManager transactionManager,
                               FileStorage fileStorage,
                               FileOperationHelper fileOperationHelper,
                               FeFileCoverService fileCoverService,
                               FileAuthRepository authRepository,
                               FileQuotaService fileQuotaService,
                               StorageDedupService storageDedupService,
                               DlpScanService dlpScanService) {
        this.fileManagerRepository = fileManagerRepository;
        this.sliceRepository = sliceRepository;
        this.redisTemplate = redisTemplate;
        this.transactionManager = transactionManager;
        this.fileStorage = fileStorage;
        this.fileOperationHelper = fileOperationHelper;
        this.fileCoverService = fileCoverService;
        this.authRepository = authRepository;
        this.fileQuotaService = fileQuotaService;
        this.storageDedupService = storageDedupService;
        this.dlpScanService = dlpScanService;
    }

    private static final int DEFAULT_SLICE_SIZE = 5 * 1024 * 1024; // 5MB
    // ✅ 20261005-陈伟华：原硬编码 /tmp/flowengine/slice/ 在 Windows 上不存在，改为 java.io.tmpdir
    //（分片是临时态，放系统临时目录语义正确；Linux 上同样可写）
    private static final String SLICE_UPLOAD_DIR =
            System.getProperty("java.io.tmpdir", "/tmp") + "/flowengine/slice/";
    private static final String SLICE_CACHE_KEY = "file:slice:";
    // ✅ 20261005-陈伟华：已上传分片集合改用 Redis Set（SADD/SMEMBERS 原子读写），
    // 消除原「读 hash 内 HashSet → 修改 → 整包回写」的 read-modify-write 并发覆盖竞态
    private static final String SLICE_SET_KEY_PREFIX = "file:slice:set:";
    private static final long SLICE_EXPIRE_HOURS = 24;

    // ==================== 秒传验证 ====================

    /**
     * 20260904-秒传验证接口
     * 通过MD5判断文件是否已存在
     */
    public QuickUploadResult checkQuickUpload(String fileName, Long fileSize, String fileMd5, 
                                               Long parentId, String userId) {
        var result = new QuickUploadResult();
        
        // ✅ 20261005-陈伟华：修复秒传查询——原实现把 fileMd5 误传到 selectFileList 的
        // fileType 参数位，且 SQL 无 md5 条件，导致秒传永远查不到 → 改用专用
        // file_md5 + create_by 查询（fe_file_manager 已新增 file_md5 列）
        List<Map<String, Object>> existingFiles = fileManagerRepository.selectFileByMd5(fileMd5, userId);
        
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

        // 20261115-chenweihua：P0-11 原实现不校验目标目录，任何登录用户可把文件上传进他人目录
        validateUploadTarget(parentId, userId);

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
        uploadContext.put("createTime", System.currentTimeMillis());
        
        redisTemplate.opsForValue().set(cacheKey, uploadContext, SLICE_EXPIRE_HOURS, TimeUnit.HOURS);
        
        // 创建分片存储目录
        String sliceDir = SLICE_UPLOAD_DIR + uploadId + "/";
        fileStorage.ensureDir(sliceDir);
        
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
     * 20261115-chenweihua：P0-11 上传目标目录校验。
     * 目标必须存在且为文件夹；操作者须为目录所有者或持有该目录的 user 级新建/所有者授权。
     * 与 canDownload 同口径（user 级评估）；dept/role 级新建授权随权限口径统一（P0-06）一并覆盖。
     */
    private void validateUploadTarget(Long parentId, String userId) {
        if (parentId == null) {
            return;
        }
        var targetOpt = fileManagerRepository.findById(parentId);
        if (targetOpt.isEmpty()) {
            throw new ServiceException("上传目标目录不存在");
        }
        FileLibrary target = targetOpt.get();
        if (!"folder".equals(target.getFileType())) {
            throw new ServiceException("上传目标必须是文件夹");
        }
        if (userId.equals(String.valueOf(target.getCreateBy()))) {
            return;
        }
        for (FileAuth auth : authRepository.findByFileId(parentId)) {
            boolean isUserAuth = FileAuth.AUTH_TYPE_USER.equals(auth.getAuthType())
                    && userId.equals(auth.getAuthObjId());
            boolean isOwnerAuth = FileAuth.AUTH_TYPE_OWNER.equals(auth.getAuthType())
                    && userId.equals(auth.getAuthObjId()) && "1".equals(auth.getOwnerAuth());
            if (isOwnerAuth || (isUserAuth && "1".equals(auth.getCreateAuth()))) {
                return;
            }
        }
        throw new ServiceException("无权在该目录下上传文件");
    }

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

        // 20261115-chenweihua：P0-11 归属校验——uploadId 可枚举时不得向他人上传任务写分片
        String contextUserId = (String) uploadContext.get("userId");
        if (contextUserId != null && !contextUserId.equals(userId)) {
            result.success = false;
            result.message = "无权操作该上传任务";
            return result;
        }

        String sliceDir = SLICE_UPLOAD_DIR + uploadId + "/";
        String sliceFile = sliceDir + "slice_" + sliceIndex;
        
        try {
            // 事务外：写盘与摘要计算都不具备回滚意义，不应占用数据库连接
            fileStorage.writeBytes(sliceData, sliceFile);
            String sliceHash = calculateMd5(sliceData);

            return new TransactionTemplate(transactionManager).execute(status -> {
                // 保存分片记录到数据库
                // 2026-11-26 chenweihua 修复落库非空约束：fe_file_upload_slice 的 file_name、chunk_total
                // 是 NOT NULL 列，此前只填分片字段导致 insert 必失败；文件信息取自 init 写入的 Redis 上下文。
                // fileSize 经 Redis JSON 往返后可能是 Integer 或 Long，统一按 Number 取值避免强转异常
                Object fileSizeObj = uploadContext.get("fileSize");
                FileUploadSlice slice = FileUploadSlice.builder()
                    .uploadId(uploadId)
                    .fileName((String) uploadContext.get("fileName"))
                    .fileSize(fileSizeObj instanceof Number ? ((Number) fileSizeObj).longValue() : null)
                    .fileSuffix((String) uploadContext.get("fileSuffix"))
                    .fileType((String) uploadContext.get("fileType"))
                    .sliceIndex(sliceIndex)
                    .sliceSize((long) sliceData.length)
                    .sliceHash(sliceHash)
                    .slicePath(sliceFile)
                    .chunkTotal((Integer) uploadContext.get("totalSlices"))
                    .status("1") // 已上传
                    .createBy(userId)
                    .createTime(LocalDateTime.now())
                    .build();

                sliceRepository.save(slice);

                // ✅ 20261005-陈伟华：新增分片用 SADD 原子写入 Redis Set，
                // 已上传数 = SCARD 实时统计，不再整包回写 hash（消除并发覆盖）
                String setKey = SLICE_SET_KEY_PREFIX + uploadId;
                redisTemplate.opsForSet().add(setKey, sliceIndex);
                Long uploadedCount = redisTemplate.opsForSet().size(setKey);
                if (uploadedCount == null) {
                    uploadedCount = 0L;
                }

                int totalSlices = (Integer) uploadContext.get("totalSlices");
                result.success = true;
                result.uploadedCount = uploadedCount.intValue();
                result.totalSlices = totalSlices;
                result.progress = (int) ((double) uploadedCount / totalSlices * 100);
                result.message = "分片" + sliceIndex + "上传成功 (" + uploadedCount + "/" + totalSlices + ")";
            
                log.info("分片上传成功: uploadId={}, sliceIndex={}, progress={}%",
                    uploadId, sliceIndex, result.progress);

                return result;
            });

        } catch (Exception e) {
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
     *
     * 20261115-chenweihua：P0-11 事务边界重构（与 uploadSlice 同模式）。
     * 原实现 @Transactional 包住全程文件 IO，慢盘把数据库连接占用到合并写完为止；
     * 现合并 IO 在事务外，仅「落库 + 分片状态」进短事务；落库失败补偿删除半成品。
     * 同时补上传上下文归属校验（防合并他人 uploadId）与目标目录权限校验。
     */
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

        // 20261115-chenweihua：P0-11 上下文归属校验——uploadId 可枚举时不得合并他人上传
        String contextUserId = (String) uploadContext.get("userId");
        if (contextUserId != null && !contextUserId.equals(userId)) {
            result.success = false;
            result.message = "无权合并该上传任务";
            return result;
        }
        validateUploadTarget(parentId, userId);

        String fileName = (String) uploadContext.get("fileName");
        Long fileSize = ((Number) uploadContext.get("fileSize")).longValue();
        String fileMd5 = (String) uploadContext.get("fileMd5");
        Integer totalSlices = (Integer) uploadContext.get("totalSlices");

        // 20261115-chenweihua：P1-03 落库前校验存储配额，超限拒绝（不限制时放行）
        fileQuotaService.checkQuota(userId, fileSize);
        
        // ✅ 20261005-陈伟华：完整性判断改为原子读取 Redis Set（兼容旧场景回退 DB 并回填）
        Set<Integer> uploadedSlices = readUploadedSlices(uploadId);
        
        // ✅ 20260604-已对齐：检查分片完整性
        if (uploadedSlices == null || uploadedSlices.size() != totalSlices) {
            result.success = false;
            result.message = "分片不完整，已上传" + (uploadedSlices != null ? uploadedSlices.size() : 0) + "个，需要" + totalSlices + "个";
            return result;
        }
        
        // 生成最终文件路径
        String dateDir = LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd"));
        // ✅ 20261005-陈伟华：原硬编码 /tmp/flowengine/file/ 改为项目统一存储目录（与 /fe/file-manager/upload 同源，Windows/Linux 均可用）
        String finalDir = fileStorage.ensureDirectory(FileStorage.MODULE_FILEMANAGER) + dateDir + "/";
        String fileSuffix = FileUtil.extName(fileName);

        // 20261017-chenweihua-安全加固：合并阶段的扩展名校验（本类原先零校验）。
        // 根因与已修的 ChunkedUploadController(P0-08) 完全同构：分片上传把文件拆成
        // {uploadId}_{index} 的小片即绕过了全部文件名/魔数校验（分片本身没有真实后缀），
        // 而真实后缀来自 initUpload 时前端传入并存入 Redis 的 fileName，合并时原样拼接落盘
        // —— 于是 init 传 fileName=shell.jsp、merge 后即生成 <uuid>.jsp，
        // 落在 filemanager 静态目录下可直接访问；同理可落 html 形成存储型 XSS。
        String normalizedSuffix = fileSuffix.toLowerCase(Locale.ROOT);
        if (normalizedSuffix.isEmpty()) {
            result.success = false;
            result.message = "文件名必须包含扩展名";
            return result;
        }
        if (FileSecurityValidator.isForbiddenExtension(normalizedSuffix)
                || FileSecurityValidator.XSS_CAPABLE_EXTENSIONS.contains(normalizedSuffix)) {
            log.warn("[分片合并] 拒绝合并不允许的文件类型: uploadId={}, suffix={}", uploadId, normalizedSuffix);
            result.success = false;
            result.message = "不允许上传该类型的文件: ." + normalizedSuffix;
            return result;
        }

        fileStorage.ensureDir(finalDir);

        String finalFileName = UUID.randomUUID().toString().replace("-", "") + "." + normalizedSuffix;
        String finalPath = finalDir + finalFileName;
        String sliceDir = SLICE_UPLOAD_DIR + uploadId + "/";

        // 事务外：合并 IO 不具备回滚意义，不占用数据库连接
        try (OutputStream out = new BufferedOutputStream(fileStorage.openOutputStream(finalPath))) {
            for (int i = 0; i < totalSlices; i++) {
                String sliceFile = sliceDir + "slice_" + i;
                if (!fileStorage.exists(sliceFile)) {
                    throw new IOException("分片" + i + "文件不存在");
                }
                try (InputStream sliceIn = fileStorage.open(sliceFile)) {
                    byte[] buffer = new byte[8192];
                    int bytesRead;
                    while ((bytesRead = sliceIn.read(buffer)) != -1) {
                        out.write(buffer, 0, bytesRead);
                    }
                }
            }
        } catch (IOException e) {
            log.error("分片合并失败: uploadId={}", uploadId, e);
            fileStorage.delete(finalPath);
            result.success = false;
            result.message = "分片合并失败: " + e.getMessage();
            return result;
        }

        // ✅ 20260604-已对齐：简化MD5验证
        // 前端使用简化MD5格式：前16KB的hex + _ + 文件大小 + _ + 文件名长度
        // 不再对整个文件计算真实MD5，直接使用前端传来的fileMd5
        String finalMd5 = fileMd5;

        // 简单验证：检查MD5格式是否符合预期（包含下划线分隔符）
        if (finalMd5 == null || !finalMd5.contains("_")) {
            log.warn("MD5格式异常: uploadId={}, md5={}", uploadId, finalMd5);
        }

        // 20261115-chenweihua：P1-08 物理去重——对合并后的全文算 SHA-256，命中已有对象则复用其
        // 物理路径（引用+1，删本次临时文件），否则登记为新对象。事务外执行文件 IO。
        String canonicalPath = storageDedupService.registerOrReuse(finalPath, fileSize, fileSuffix);

        // 20261115-chenweihua：P2-04 DLP 敏感检测——文本类文件扫描身份证/手机号/银行卡，命中打「敏感」标签。
        // 扫描失败不阻断上传；Office/PDF 正文抽取需 Tika，属后续增强。
        String dlpTags = null;
        try {
            java.util.Set<String> hits = dlpScanService.scanFile(canonicalPath, fileSuffix);
            if (!hits.isEmpty()) {
                dlpTags = DlpScanService.SENSITIVE_TAG;
                log.info("[DLP] 检出敏感内容: uploadId={}, types={}", uploadId, hits);
            }
        } catch (Exception e) {
            log.warn("[DLP] 扫描异常，跳过: uploadId={}", uploadId, e);
        }

        FileLibrary file = FileLibrary.builder()
                .fileName(fileName)
                .filePath(canonicalPath)
                .fileHref("/fe/file/download/" + dateDir + "/" + finalFileName)
                .fileSize(fileSize)
                .fileSuffix(fileSuffix)
                .fileMd5(finalMd5)
                .fileType(getFileType(fileSuffix))
                .tags(dlpTags)
                .fileParentId(parentId)
                // 20261005-陈伟华：层级与父路径按父节点推导，深层子目录不再被记成第 1 层
                .fileFloor(fileOperationHelper.resolveFloor(parentId))
                .fileParentPath(fileOperationHelper.resolveParentPath(parentId))
                .fileNum(generateFileNum())
                .recycleFlag("0")
                .delFlag("0")
                .versionNum(1)
                .createBy(userId)
                .createTime(LocalDateTime.now())
                .updateBy(userId)
                .updateTime(LocalDateTime.now())
                .build();

        // 短事务：仅元数据落库与分片状态更新
        FileLibrary savedFile;
        try {
            savedFile = new TransactionTemplate(transactionManager).execute(status -> {
                FileLibrary saved = fileManagerRepository.save(file);
                sliceRepository.updateStatusByUploadId(uploadId, "2"); // 已完成
                return saved;
            });
        } catch (Exception e) {
            log.error("分片合并落库失败: uploadId={}", uploadId, e);
            // 事务回滚无法回收已合并的物理文件，补偿删除避免孤儿
            fileStorage.delete(finalPath);
            result.success = false;
            result.message = "分片合并落库失败: " + e.getMessage();
            return result;
        }

        // 事务提交后：清理分片与 Redis 上下文
        cleanUpSlices(sliceDir);
        redisTemplate.delete(cacheKey);
        redisTemplate.delete(SLICE_SET_KEY_PREFIX + uploadId);

        result.success = true;
        result.fileId = savedFile.getId();
        result.filePath = finalPath;
        result.message = "文件上传成功";

        log.info("分片合并成功: uploadId={}, fileId={}, fileName={}", uploadId, savedFile.getId(), fileName);

        // 20261114-chenweihua：封面异步生成，失败不影响上传结果
        fileCoverService.generateCoverAsync(savedFile.getId());

        return result;
    }

    // ==================== 查询已上传分片 ====================

    /**
     * 20260401-查询已上传的分片
     */
    public Set<Integer> getUploadedSlices(String uploadId) {
        return readUploadedSlices(uploadId);
    }

    /**
     * ✅ 20261005-陈伟华：原子读取已上传分片集合（Redis Set，SADD/SMEMBERS）。
     * 集合为空时回退查 DB（status=1 的有效分片）并回填 Set，兼容旧版 hash 上下文
     * 已过期/丢失后仍需读取分片集合的场景。
     */
    private Set<Integer> readUploadedSlices(String uploadId) {
        String setKey = SLICE_SET_KEY_PREFIX + uploadId;
        Set<Object> members = redisTemplate.opsForSet().members(setKey);
        if (members != null && !members.isEmpty()) {
            return members.stream()
                .map(o -> ((Number) o).intValue())
                .collect(Collectors.toSet());
        }
        List<FileUploadSlice> slices = sliceRepository.findByUploadId(uploadId);
        if (slices == null || slices.isEmpty()) {
            return new HashSet<>();
        }
        Set<Integer> existing = slices.stream()
            .filter(s -> "1".equals(s.getStatus()))
            .map(FileUploadSlice::getSliceIndex)
            .collect(Collectors.toSet());
        for (Integer idx : existing) {
            redisTemplate.opsForSet().add(setKey, idx);
        }
        return existing;
    }

    // ==================== 取消上传 ====================

    /**
     * 20260401-取消分片上传
     * 20261115-chenweihua：P0-11 补归属校验，不得取消他人上传任务
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean cancelUpload(String uploadId, String userId) {
        String cacheKey = SLICE_CACHE_KEY + uploadId;

        // 归属校验：上下文存在且非本人发起时拒绝（上下文已过期则视为可清理的孤儿）
        @SuppressWarnings("unchecked")
        Map<String, Object> uploadContext = (Map<String, Object>) redisTemplate.opsForValue().get(cacheKey);
        if (uploadContext != null) {
            String contextUserId = (String) uploadContext.get("userId");
            if (contextUserId != null && !contextUserId.equals(userId)) {
                return false;
            }
        }

        // 删除Redis缓存（上下文 + 分片集合）
        redisTemplate.delete(cacheKey);
        redisTemplate.delete(SLICE_SET_KEY_PREFIX + uploadId);
        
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

    /** 20261019-安全整改（L-7 同类问题的遗漏项）：分片文件编号属物理文件名，随机源须为密码学安全。 */
    private static final SecureRandom ID_RANDOM = new SecureRandom();

    private String generateFileNum() {
        // 20261019-安全整改：原用 new Random()（线性同余发生器），与本项目 L-7 口径不一致。
        // 输出形状不变：'F' + 毫秒时间戳 + 3 位数字。
        return "F" + System.currentTimeMillis() + String.format("%03d", ID_RANDOM.nextInt(1000));
    }

    private void cleanUpSlices(String sliceDir) {
        try {
            for (String name : fileStorage.list(sliceDir)) {
                fileStorage.delete(sliceDir + name);
            }
            if (fileStorage.exists(sliceDir)) {
                fileStorage.delete(sliceDir);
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
