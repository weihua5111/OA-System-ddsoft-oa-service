package org.flowengine.filemanager.application.filemanager.service;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.filemanager.application.filemanager.dto.BatchRestoreResultDTO;
import org.flowengine.filemanager.application.filemanager.dto.CopyFileRequest;
import org.flowengine.filemanager.application.filemanager.dto.CopyFileResultDTO;
import org.flowengine.filemanager.application.filemanager.dto.CreateDocRequest;
import org.flowengine.filemanager.application.filemanager.dto.FeFileUploadDTO;
import org.flowengine.filemanager.application.filemanager.helper.FileOperationHelper;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileAuth;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileAuthRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileRecycleRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.AsyncTaskRepository;
import org.flowengine.filemanager.domain.service.filemanager.FileStorage;
import org.flowengine.filemanager.domain.service.filemanager.event.FileDeletedEvent;
import org.flowengine.filemanager.domain.service.filemanager.event.FileMovedEvent;
import org.flowengine.filemanager.domain.service.filemanager.event.FileRecycledEvent;
import org.flowengine.filemanager.domain.service.filemanager.event.FileRenamedEvent;
import org.flowengine.filemanager.domain.service.filemanager.event.FileRestoredEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.io.*;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.security.SecureRandom;

/**
 * 20260401-文件操作服务
 * 高性能拆分：按业务域拆分Service，单类≤300行，单方法≤30行
 * 
 * 20260904-DDD整改：使用 Repository 接口替代直接依赖 Mapper
 * 20260909-chenweihua-增加缓存使用：集成FeFileManagerCacheService，操作时失效缓存
 * 20260909-chenweihua-统一异常处理：使用ServiceException替代IllegalArgumentException和RuntimeException
 */
@Slf4j
@Service
public class FeFileOperationService {

    /** 20261018-chenweihua-安全整改（L-7）：ID/物理文件名后缀改用密码学安全随机源。 */
    /** Math.random() 是线性同余发生器，观测若干次输出即可推算后续值，文件名与业务 ID 可被预测。 */
    private static final SecureRandom ID_RANDOM = new SecureRandom();

    /**
     * 20261115-chenweihua：P0-01 回收站保留天数。
     * 原实现 moveToRecycle 不写 expire_time（NULL 永不过期），定时清理形同虚设；
     * 30 天与清理任务注释宣称的口径对齐，到期后联动软删主表并回收物理文件。
     */
    private static final int RECYCLE_RETENTION_DAYS = 30;

    /** 20261115-chenweihua：P0-01 到期清理单批上限，避免一次事务处理过多记录 */
    private static final int PURGE_BATCH_SIZE = 500;

    /**
     * 20261115-chenweihua：P3-10 批量移动单次上限。
     * 每个文件含防环上溯 + 可能的整棵子树重算，事务耗时随数量线性放大，
     * 必须有上限兜底；独立于 PURGE_BATCH_SIZE，两者业务语义不同不共用常量。
     */
    private static final int BATCH_MOVE_MAX_SIZE = 500;

    /**
     * 20261115-chenweihua：P0-07 父链上溯深度上限。
     * 与 FeFileAuthService.MAX_PARENT_DEPTH 同口径：正常目录树远小于此值，
     * 只用于兜底历史脏数据成环时不死循环。
     */
    private static final int MAX_PARENT_DEPTH = 64;

    private final FileManagerRepository fileManagerRepository;
    private final FileAuthRepository authRepository;
    private final FileRecycleRepository recycleRepository;
    private final AsyncTaskRepository asyncTaskRepository;
    private final ObjectMapper objectMapper;
    private final FeFileManagerCacheService cacheService;
    private final FileOperationHelper fileOperationHelper;
    // 20261005-chenweihua：文件存储端口，模板复制/空白文档写入/物理复制统一走存储抽象
    private final FileStorage fileStorage;
    // 20261005-chenweihua：领域事件发布器，删除/移动/重命名/还原后发布事实事件，消费方解耦
    private final ApplicationEventPublisher eventPublisher;
    /** 20261114-chenweihua：文件落库后异步生成首屏封面 */
    private final FeFileCoverService fileCoverService;
    /** 20261115-chenweihua：P1-08 删除时按引用计数释放物理文件 */
    private final StorageDedupService storageDedupService;

    public FeFileOperationService(FileManagerRepository fileManagerRepository,
                                  FileAuthRepository authRepository,
                                  FileRecycleRepository recycleRepository,
                                  AsyncTaskRepository asyncTaskRepository,
                                  ObjectMapper objectMapper,
                                  FileOperationHelper fileOperationHelper,
                                  FeFileManagerCacheService cacheService,
                                  FileStorage fileStorage,
                                  ApplicationEventPublisher eventPublisher,
                                  FeFileCoverService fileCoverService,
                                  StorageDedupService storageDedupService) {
        this.fileManagerRepository = fileManagerRepository;
        this.authRepository = authRepository;
        this.recycleRepository = recycleRepository;
        this.asyncTaskRepository = asyncTaskRepository;
        this.objectMapper = objectMapper;
        this.fileOperationHelper = fileOperationHelper;
        this.cacheService = cacheService;
        this.fileStorage = fileStorage;
        this.eventPublisher = eventPublisher;
        this.fileCoverService = fileCoverService;
        this.storageDedupService = storageDedupService;
    }

    /**
     * 20260904-创建文件夹
     * 使用领域模型创建文件夹，自动授权创建者所有权限
     * 
     * 开发时间：2026-09-09
     * 作者：chenweihua
     * 优化：提取到FileOperationHelper避免代码重复
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createFolder(String folderName, Long parentId, String userId, String userName) {
        return fileOperationHelper.createFolder(folderName, parentId, userId, userName);
    }

    /**
     * 20260904-保存上传的文件记录
     * 上传文件后调用此方法将文件信息保存到数据库
     */
    @Transactional(rollbackFor = Exception.class)
    public Long saveUploadedFile(String fileName, Long fileSize, String fileType, String fileSuffix,
                                  String fileHref, String filePath, Long parentId,
                                  String userId, String userName) {
        FeFileUploadDTO dto = new FeFileUploadDTO(
                "local", fileName, fileSize, fileType, fileSuffix,
                parentId, null, "0", null, null, null);
        return saveFile(dto, fileHref, filePath, userId, userName);
    }

    /**
     * 20260904-保存文件记录（上传后注册到数据库）
     * 使用领域模型创建文件记录，自动授权创建者所有权限
     * 20260909-chenweihua-增加缓存失效：保存文件后预填充缓存
     */
    @Transactional(rollbackFor = Exception.class)
    public Long saveFile(FeFileUploadDTO dto, String fileHref, String filePath, String userId, String userName) {
        FileLibrary file = FileLibrary.builder()
                .fileName(dto.getFileName())
                .fileSize(dto.getFileSize())
                .fileType(dto.getFileType())
                .fileSuffix(dto.getFileSuffix())
                .fileHref(fileHref)
                .filePath(filePath)
                .fileParentId(dto.getFileParentId())
                // 20261005-陈伟华：层级与父路径按父节点推导，深层子目录不再被记成第 1 层
                .fileFloor(fileOperationHelper.resolveFloor(dto.getFileParentId()))
                .fileParentPath(fileOperationHelper.resolveParentPath(dto.getFileParentId()))
                .versionNum(1)
                .recycleFlag("0")
                .fileNum(generateFileNum())
                .libraryFlag(dto.getLibraryId() != null ? "1" : "0")
                .libraryId(dto.getLibraryId())
                .isPublic(dto.getIsPublic())
                .description(dto.getDescription())
                .tags(dto.getTags())
                .delFlag("0")
                .createBy(userId)
                .createTime(LocalDateTime.now())
                .updateBy(userId)
                .updateTime(LocalDateTime.now())
                .fileExists(1) // 新上传的文件默认存在
                .fileExistsCheckTime(LocalDateTime.now())
                .build();
        
        FileLibrary savedFile = fileManagerRepository.save(file);
        
        // 预填充缓存 - 缓存完整的文件信息
        Map<String, Object> fileDetail = new HashMap<>();
        fileDetail.put("id", savedFile.getId());
        fileDetail.put("fileName", savedFile.getFileName());
        fileDetail.put("fileSize", savedFile.getFileSize());
        fileDetail.put("fileType", savedFile.getFileType());
        fileDetail.put("fileSuffix", savedFile.getFileSuffix());
        fileDetail.put("fileHref", savedFile.getFileHref());
        fileDetail.put("filePath", savedFile.getFilePath());
        fileDetail.put("fileParentId", savedFile.getFileParentId());
        fileDetail.put("fileFloor", savedFile.getFileFloor());
        fileDetail.put("versionNum", savedFile.getVersionNum());
        fileDetail.put("recycleFlag", savedFile.getRecycleFlag());
        fileDetail.put("fileNum", savedFile.getFileNum());
        fileDetail.put("libraryFlag", savedFile.getLibraryFlag());
        fileDetail.put("libraryId", savedFile.getLibraryId());
        fileDetail.put("isPublic", savedFile.getIsPublic());
        fileDetail.put("description", savedFile.getDescription());
        fileDetail.put("tags", savedFile.getTags());
        fileDetail.put("delFlag", savedFile.getDelFlag());
        fileDetail.put("createBy", savedFile.getCreateBy());
        fileDetail.put("createTime", savedFile.getCreateTime());
        fileDetail.put("updateBy", savedFile.getUpdateBy());
        fileDetail.put("updateTime", savedFile.getUpdateTime());
        cacheService.cacheFileDetail(savedFile.getId(), fileDetail);
        
        // 创建者自动拥有所有权限
        FileAuth auth = fileOperationHelper.createOwnerAuth(savedFile.getId(), userId, userName);
        authRepository.save(auth);
        
        // 批量授权
        if (dto.getAuthGrants() != null && !dto.getAuthGrants().isEmpty()) {
            fileOperationHelper.batchCreateAuth(savedFile.getId(), dto.getAuthGrants());
        }

        // 20261114-chenweihua：事务提交后再生成封面，避免异步线程读不到刚插入的记录
        scheduleCoverGeneration(savedFile.getId());

        return savedFile.getId();
    }

    /**
     * 20261114-chenweihua：文件记录落库后异步生成首屏封面。
     *
     * <p>saveFile 是事务方法：如果直接在方法里触发异步任务，异步线程可能在事务提交前
     * 查不到这条记录。这里注册 afterCommit 回调，没有事务时（例如被非事务调用）直接触发。</p>
     */
    private void scheduleCoverGeneration(Long fileId) {
        if (fileId == null) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    fileCoverService.generateCoverAsync(fileId);
                }
            });
        } else {
            fileCoverService.generateCoverAsync(fileId);
        }
    }

    /**
     * 20260904-移动文件到回收站
     * 批量将文件移动到回收站，同时记录到回收站表
     * 20260909-chenweihua-增加缓存失效：移动到回收站后失效缓存
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean moveToRecycle(List<Long> fileIds, String userId) {
        if (fileIds == null || fileIds.isEmpty()) {
            return false;
        }

        // ✅ 20261005-chenweihua：P0-4 越权修复——批量归属断言，任一文件非本人所有即拒绝并回滚
        for (Long fileId : fileIds) {
            requireFileOwner(fileId, userId);
        }

        // 批量更新回收标识
        fileManagerRepository.batchUpdateRecycleFlag(fileIds, "1");

        // 记录到回收站 - 通过文件ID查询文件信息
        for (Long fileId : fileIds) {
            var file = fileManagerRepository.findById(fileId);
            if (file.isPresent()) {
                var fileLibrary = file.get();
                Map<String, Object> r = new HashMap<>();
                r.put("fileId", fileLibrary.getId());
                r.put("fileName", fileLibrary.getFileName());
                r.put("fileSize", fileLibrary.getFileSize());
                r.put("fileType", fileLibrary.getFileType());
                r.put("fileHref", fileLibrary.getFileHref());
                r.put("fileFloor", fileLibrary.getFileFloor());
                r.put("filePath", fileLibrary.getFilePath());
                r.put("recycleTime", LocalDateTime.now());
                // 20261115-chenweihua：P0-01 必须写到期时间，否则 NULL 记录永远不会被清理任务命中
                r.put("expireTime", LocalDateTime.now().plusDays(RECYCLE_RETENTION_DAYS));
                r.put("deleteBy", userId);
                recycleRepository.insert(r);

                // 20261005-chenweihua：发布「移入回收站」领域事件（审计/索引/通知消费方解耦）
                eventPublisher.publishEvent(new FileRecycledEvent(
                        fileLibrary.getId(), fileLibrary.getFileName(), userId, LocalDateTime.now()));
            }
            
            // 失效缓存
            cacheService.evictCache(fileId);
        }
        return true;
    }

    /**
     * 20261115-chenweihua：P0-01 回收站到期清理（定时任务入口）。
     * 原实现只 DELETE 回收站台账行：主表记录（recycle_flag='1'）与物理文件永不回收，
     * 且 moveToRecycle 不写 expire_time 导致根本没有记录能到期。
     * 现按「软删主表（文件夹含整棵子树）→ 删权限 → 删台账 → 事务提交后删物理文件」执行。
     *
     * @return 本批处理的到期记录数
     */
    @Transactional(rollbackFor = Exception.class)
    public int purgeExpiredRecycle() {
        List<Map<String, Object>> expired = recycleRepository.selectExpired(PURGE_BATCH_SIZE);
        if (expired.isEmpty()) {
            return 0;
        }

        List<String> physicalPaths = new ArrayList<>();
        for (Map<String, Object> record : expired) {
            Long fileId = record.get("fileId") != null ? ((Number) record.get("fileId")).longValue() : null;
            if (fileId == null) {
                recycleRepository.deleteById(((Number) record.get("id")).longValue());
                continue;
            }

            var fileOpt = fileManagerRepository.findById(fileId);
            // 主表仍在回收站态才联动删除；已还原/已彻底删除的只清台账，绝不误删物理文件
            if (fileOpt.isPresent() && "1".equals(fileOpt.get().getRecycleFlag())) {
                List<Long> affectedIds = "folder".equals(fileOpt.get().getFileType())
                        ? fileManagerRepository.selectDescendantIds(fileId)
                        : List.of(fileId);
                for (Map<String, Object> row : fileManagerRepository.selectPhysicalPathsByIds(affectedIds)) {
                    String path = (String) row.get("filePath");
                    if (path != null && !path.isEmpty() && !"folder".equals(row.get("fileType"))) {
                        physicalPaths.add(path);
                    }
                }
                fileManagerRepository.batchDeleteByIds(affectedIds);
                for (Long affectedId : affectedIds) {
                    authRepository.deleteByFileId(affectedId);
                    cacheService.evictCache(affectedId);
                }
            }
            recycleRepository.deleteByFileId(fileId);
        }

        deletePhysicalAfterCommit(physicalPaths);
        log.info("[PurgeRecycle] 到期清理完成: 记录数={}, 物理文件数={}", expired.size(), physicalPaths.size());
        return expired.size();
    }

    /**
     * 20261115-chenweihua：P0-12 物理删除统一推迟到事务提交后。
     * 原实现在事务内删物理文件，事务回滚时元数据恢复而文件已不可恢复。
     * 无事务上下文时（理论上不存在，防御性兜底）立即删除。
     * 20261115-chenweihua：P1-08 删除前按引用计数释放，仍有其它文件共享时不删物理文件。
     */
    private void deletePhysicalAfterCommit(List<String> paths) {
        if (paths.isEmpty()) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    for (String path : paths) {
                        releaseAndDeletePhysical(path);
                    }
                }
            });
        } else {
            for (String path : paths) {
                releaseAndDeletePhysical(path);
            }
        }
    }

    /**
     * 20261115-chenweihua：P1-08 引用感知删除。release 返回 true（引用归零或存量无台账）才删物理文件；
     * 仍被其它文件共享时跳过，避免误删共享内容。
     */
    private void releaseAndDeletePhysical(String path) {
        if (storageDedupService.release(path)) {
            deletePhysicalFile(path);
        }
    }

    /**
     * 20260904-从回收站还原文件
     * 批量将文件从回收站还原，同时清除回收站记录
     * 20260909-chenweihua-增加缓存失效：还原文件后失效缓存
     * ✅ 20260910-添加file_exists重置：还原文件时重置file_exists为null，需要重新检查物理文件
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean restoreFromRecycle(List<Long> fileIds, String userId) {
        if (fileIds == null || fileIds.isEmpty()) {
            return false;
        }

        // ✅ R2-C 审计 C-10：还原前逐个校验归属，非所有者的文件拒绝还原（与 permanentDelete 口径一致）
        for (Long fileId : fileIds) {
            requireFileOwner(fileId, userId);
        }

        fileManagerRepository.batchUpdateRecycleFlag(fileIds, "0");
        
        for (Long fileId : fileIds) {
            recycleRepository.deleteByFileId(fileId);
            
            // 重置file_exists字段为null，表示需要重新检查物理文件
            try {
                fileManagerRepository.updateFileExists(fileId, 1, LocalDateTime.now());
                log.info("还原文件，重置file_exists标记: fileId={}", fileId);
            } catch (Exception e) {
                log.error("重置file_exists标记失败: fileId={}, error={}", fileId, e.getMessage());
            }

            // 20261005-chenweihua：发布「从回收站还原」领域事件
            fileManagerRepository.findById(fileId).ifPresent(fl -> eventPublisher.publishEvent(
                    new FileRestoredEvent(fl.getId(), fl.getFileName(), userId, LocalDateTime.now())));

            // 失效缓存
            cacheService.evictCache(fileId);
        }
        return true;
    }

    /**
     * 20260904-批量还原回收站文件
     * 批量还原回收站文件，返回详细的还原结果
     */
    @Transactional(rollbackFor = Exception.class)
    public List<BatchRestoreResultDTO> batchRestore(List<Long> fileIds, String userId, String userName) {
        List<BatchRestoreResultDTO> results = new ArrayList<>();

        if (fileIds == null || fileIds.isEmpty()) {
            log.warn("[BatchRestore] 文件ID列表为空");
            return results;
        }

        int successCount = 0;
        int failCount = 0;

        for (Long fileId : fileIds) {
            BatchRestoreResultDTO result = new BatchRestoreResultDTO();
            result.setFileId(fileId);

            try {
                // 1. 从回收站表查询文件信息
                Map<String, Object> recycleRecord = recycleRepository.selectByFileId(fileId);
                if (recycleRecord == null) {
                    result.setSuccess(false);
                    result.setErrorMessage("回收站记录不存在");
                    failCount++;
                    log.warn("[BatchRestore] 回收站记录不存在: fileId={}", fileId);
                } else {
                    result.setFileName((String) recycleRecord.get("fileName"));
                    result.setFileType((String) recycleRecord.get("fileType"));

                    // 2. 从主表查询文件信息（用于验证）
                    var file = fileManagerRepository.findById(fileId);
                    if (file.isEmpty()) {
                        result.setSuccess(false);
                        result.setErrorMessage("文件记录不存在");
                        failCount++;
                        log.warn("[BatchRestore] 文件记录不存在: fileId={}", fileId);
                    } else {
                        // 3. 更新主表 recycle_flag 为 '0'
                        fileManagerRepository.batchUpdateRecycleFlag(List.of(fileId), "0");

                        // 4. 重置file_exists字段为1，假设文件存在（下次查询时会验证）
                        try {
                            fileManagerRepository.updateFileExists(fileId, 1, LocalDateTime.now());
                            log.info("[BatchRestore] 重置file_exists标记: fileId={}", fileId);
                        } catch (Exception e) {
                            log.error("[BatchRestore] 重置file_exists标记失败: fileId={}, error={}", fileId, e.getMessage());
                        }

                        // 5. 从回收站表删除记录
                        recycleRepository.deleteByFileId(fileId);

                        result.setSuccess(true);
                        result.setRestoreTime(LocalDateTime.now());
                        successCount++;

                        log.info("[BatchRestore] 还原成功: fileId={}, fileName={}, operator={}",
                                fileId, recycleRecord.get("fileName"), userName);
                    }
                }
            } catch (Exception e) {
                result.setSuccess(false);
                result.setErrorMessage("还原失败: " + e.getMessage());
                failCount++;
                log.error("[BatchRestore] 还原异常: fileId={}, error={}", fileId, e.getMessage(), e);
            }

            results.add(result);
        }

        log.info("[BatchRestore] 批量还原完成: total={}, success={}, fail={}, operator={}",
                fileIds.size(), successCount, failCount, userName);

        return results;
    }

    /**
     * 20260904-彻底删除文件（从回收站）
     * 彻底删除文件及其权限记录和回收站记录，同时清理物理文件
     * 20260909-chenweihua-增加缓存失效：彻底删除后失效缓存
     * ✅ 20260910-完善：实现权限删除逻辑
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean permanentDelete(List<Long> fileIds, String userId) {
        if (fileIds == null || fileIds.isEmpty()) {
            return false;
        }

        // ✅ 20261005-chenweihua：P0-4 越权修复——批量归属断言，任一文件非本人所有即拒绝并回滚
        for (Long fileId : fileIds) {
            requireFileOwner(fileId, userId);
        }

        // 20261115-chenweihua：P0-12 物理路径先收集，事务提交后再删，回滚时文件仍可恢复
        List<String> physicalPaths = new ArrayList<>();
        for (Long fileId : fileIds) {
            // 删除记录前先取 filePath 供提交后清理物理文件
            var file = fileManagerRepository.findById(fileId);
            String deletedName = null;
            String deletedPath = null;
            String deletedHref = null;
            if (file.isPresent()) {
                var fileLibrary = file.get();
                deletedName = fileLibrary.getFileName();
                deletedPath = fileLibrary.getFilePath();
                deletedHref = fileLibrary.getFileHref();
                if (fileLibrary.getFilePath() != null && !fileLibrary.getFilePath().isEmpty()) {
                    physicalPaths.add(fileLibrary.getFilePath());
                }
            }
            fileManagerRepository.deleteById(fileId);
            
            // 删除文件权限
            authRepository.deleteByFileId(fileId);
            
            // 删除回收站记录
            recycleRepository.deleteByFileId(fileId);
            
            // 失效缓存
            cacheService.evictCache(fileId);

            // 20261005-chenweihua：发布「彻底删除」领域事件（审计/索引清理/生命周期治理消费方解耦）
            eventPublisher.publishEvent(new FileDeletedEvent(
                    fileId, deletedName, deletedPath, deletedHref, userId, LocalDateTime.now()));
        }
        deletePhysicalAfterCommit(physicalPaths);
        return true;
    }

    /**
     * 20260904-移动文件到指定目录
     * 将文件移动到指定的父目录
     * 20260909-chenweihua-增加缓存失效：移动文件后失效缓存
     * ✅ 20260910-添加file_exists重置：移动文件时重置file_exists为1，假设文件存在
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean moveFile(Long fileId, Long targetParentId, String userId) {
        var file = fileManagerRepository.findById(fileId);
        if (file.isEmpty()) {
            return false;
        }
        // ✅ 20261005-chenweihua：P0-4 越权修复——移动前校验归属
        requireFileOwner(fileId, userId);

        // 20261115-chenweihua：P0-07 目标必须是存在的文件夹，且不能是自身子孙（防环）
        validateMoveTarget(fileId, targetParentId);

        var fileLibrary = file.get();
        var updatedFile = FileLibrary.builder()
                .id(fileLibrary.getId())
                .fileName(fileLibrary.getFileName())
                .fileSize(fileLibrary.getFileSize())
                .fileType(fileLibrary.getFileType())
                .fileSuffix(fileLibrary.getFileSuffix())
                .fileHref(fileLibrary.getFileHref())
                .filePath(fileLibrary.getFilePath())
                .fileParentId(targetParentId)
                // 20261005-陈伟华：移动后层级与父路径必须按「目标父节点」重算，
                // 原实现沿用旧父路径且把任意目标层级都写成 1
                .fileFloor(fileOperationHelper.resolveFloor(targetParentId))
                .fileParentPath(fileOperationHelper.resolveParentPath(targetParentId))
                .fileOrigUrl(fileLibrary.getFileOrigUrl())
                .versionNum(fileLibrary.getVersionNum())
                .delFlag(fileLibrary.getDelFlag())
                .recycleFlag(fileLibrary.getRecycleFlag())
                .fileNum(fileLibrary.getFileNum())
                .libraryFlag(fileLibrary.getLibraryFlag())
                .libraryId(fileLibrary.getLibraryId())
                .libraryType(fileLibrary.getLibraryType())
                .isPublic(fileLibrary.getIsPublic())
                .description(fileLibrary.getDescription())
                .tags(fileLibrary.getTags())
                .sortOrder(fileLibrary.getSortOrder())
                .createBy(fileLibrary.getCreateBy())
                .createTime(fileLibrary.getCreateTime())
                .updateBy(userId)
                .updateTime(LocalDateTime.now())
                .tenantCode(fileLibrary.getTenantCode())
                .remark(fileLibrary.getRemark())
                .cover(fileLibrary.getCover())
                .title(fileLibrary.getTitle())
                .fontSize(fileLibrary.getFontSize())
                .titleBackground(fileLibrary.getTitleBackground())
                .backgroundColor(fileLibrary.getBackgroundColor())
                .backgroundImageUrl(fileLibrary.getBackgroundImageUrl())
                .layout(fileLibrary.getLayout())
                .tabNum(fileLibrary.getTabNum())
                .libraryCategory(fileLibrary.getLibraryCategory())
                .icon(fileLibrary.getIcon())
                .color(fileLibrary.getColor())
                .status(fileLibrary.getStatus())
                .fileExists(1) // 移动文件时重置为存在，下次查询会验证
                .fileExistsCheckTime(LocalDateTime.now())
                .build();
        
        fileManagerRepository.update(updatedFile);
        
        // 失效缓存
        cacheService.evictCache(fileId);

        // 20261115-chenweihua：P0-07 移动文件夹时整棵子树的 floor/parentPath 必须随之重算，
        // 原实现只更新被移动节点本身，子孙派生列全部失真
        if ("folder".equals(fileLibrary.getFileType())) {
            String parentPath = updatedFile.getFileParentPath();
            String prefix = (parentPath == null || parentPath.isEmpty()) ? "" : parentPath;
            recomputeSubtreePlacement(fileId, updatedFile.getFileFloor(),
                    prefix + "/" + updatedFile.getFileName(), userId);
        }

        // 20261005-chenweihua：发布「文件移动」领域事件（审计/索引路径变更/权限继承重算消费方解耦）
        eventPublisher.publishEvent(new FileMovedEvent(
                fileId, fileLibrary.getFileName(), fileLibrary.getFileParentId(),
                targetParentId, userId, LocalDateTime.now()));

        return true;
    }

    /**
     * 20261115-chenweihua：P3-10 批量移动。
     * 前端原先 Promise.all 逐个调 /move：N 个独立事务，部分失败无法回滚，
     * 且 N 次防环上溯查询放大 DB 压力。收口为单事务：任一文件失败整体回滚。
     * 逐个复用 moveFile 的归属校验 + 防环 + 子树 floor/parentPath 重算，
     * 不另写批量 SQL——子树重算逻辑只此一处，复制一份必然随迭代漂移。
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean batchMove(List<Long> fileIds, Long targetParentId, String userId) {
        if (fileIds == null || fileIds.isEmpty()) {
            throw new ServiceException("文件ID列表不能为空");
        }
        // 去重保序：重复 ID 会导致同一文件重复重算子树/重复发事件，无意义且拖长事务
        List<Long> distinctIds = fileIds.stream().filter(java.util.Objects::nonNull).distinct().toList();
        if (distinctIds.isEmpty()) {
            throw new ServiceException("文件ID列表不能为空");
        }
        // 上限与 PURGE_BATCH_SIZE 同口径：单事务处理量兜底，防止超长事务锁表
        if (distinctIds.size() > BATCH_MOVE_MAX_SIZE) {
            throw new ServiceException("单次批量移动不能超过 " + BATCH_MOVE_MAX_SIZE + " 个文件");
        }
        for (Long fileId : distinctIds) {
            // moveFile 对不存在的文件返回 false 而非抛异常；批量语义下必须转异常触发整体回滚，
            // 否则会出现"部分移动成功但前端收到成功"的静默不一致
            boolean moved = moveFile(fileId, targetParentId, userId);
            if (!moved) {
                throw new ServiceException("文件不存在：" + fileId);
            }
        }
        return true;
    }

    /**
     * 20261115-chenweihua：P0-07 移动目标校验。
     * 目标必须存在且为文件夹；沿目标父链上溯，命中被移动节点即构成环，拒绝。
     * 深度上限兜底历史脏数据成环，避免死循环。
     */
    private void validateMoveTarget(Long fileId, Long targetParentId) {
        if (targetParentId == null) {
            return;
        }
        var targetOpt = fileManagerRepository.findById(targetParentId);
        if (targetOpt.isEmpty()) {
            throw new ServiceException("目标目录不存在");
        }
        if (!"folder".equals(targetOpt.get().getFileType())) {
            throw new ServiceException("移动目标必须是文件夹");
        }
        Long cursor = targetParentId;
        for (int depth = 0; cursor != null && depth < MAX_PARENT_DEPTH; depth++) {
            if (cursor.equals(fileId)) {
                throw new ServiceException("不能将文件夹移动到自身或其子目录下");
            }
            var node = fileManagerRepository.findById(cursor);
            if (node.isEmpty()) {
                break;
            }
            cursor = node.get().getFileParentId();
        }
    }

    /**
     * 20261115-chenweihua：P0-07 BFS 重算子树落位派生列。
     * 子节点 file_floor = 父节点 floor + 1，file_parent_path = 父节点完整路径。
     * visited 集合兜底历史脏数据成环；定向更新列，不整行覆盖。
     */
    private void recomputeSubtreePlacement(Long rootId, int rootFloor, String rootFullPath, String userId) {
        List<Map<String, Object>> nodes = fileManagerRepository.selectTreeNodesByRoot(rootId);
        if (nodes.size() <= 1) {
            return;
        }
        Map<Long, List<Map<String, Object>>> childrenByParent = new HashMap<>();
        for (Map<String, Object> node : nodes) {
            Long pid = node.get("fileParentId") != null ? ((Number) node.get("fileParentId")).longValue() : null;
            if (pid != null) {
                childrenByParent.computeIfAbsent(pid, k -> new ArrayList<>()).add(node);
            }
        }
        record Pending(Long id, int floor, String fullPath) {}
        java.util.Deque<Pending> queue = new java.util.ArrayDeque<>();
        queue.add(new Pending(rootId, rootFloor, rootFullPath));
        Set<Long> visited = new HashSet<>();
        LocalDateTime now = LocalDateTime.now();
        while (!queue.isEmpty()) {
            Pending current = queue.poll();
            if (!visited.add(current.id())) {
                continue;
            }
            for (Map<String, Object> child : childrenByParent.getOrDefault(current.id(), List.of())) {
                Long childId = ((Number) child.get("id")).longValue();
                int childFloor = current.floor() + 1;
                fileManagerRepository.updatePlacement(childId, childFloor, current.fullPath(), userId, now);
                cacheService.evictCache(childId);
                queue.add(new Pending(childId, childFloor, current.fullPath() + "/" + child.get("fileName")));
            }
        }
    }

    /**
     * 20260904-重命名文件
     * 修改文件名称
     * 20260909-chenweihua-增加缓存失效：重命名文件后失效缓存
     * ✅ 20260910-添加file_exists重置：重命名文件时重置file_exists为1，假设文件存在
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean renameFile(Long fileId, String newName, String userId) {
        var file = fileManagerRepository.findById(fileId);
        if (file.isEmpty()) {
            return false;
        }
        // ✅ 20261005-chenweihua：P0-4 越权修复——重命名前校验归属
        requireFileOwner(fileId, userId);

        var fileLibrary = file.get();
        var updatedFile = FileLibrary.builder()
                .id(fileLibrary.getId())
                .fileName(newName)
                .fileSize(fileLibrary.getFileSize())
                .fileType(fileLibrary.getFileType())
                .fileSuffix(fileLibrary.getFileSuffix())
                .fileHref(fileLibrary.getFileHref())
                .filePath(fileLibrary.getFilePath())
                .fileParentId(fileLibrary.getFileParentId())
                .fileFloor(fileLibrary.getFileFloor())
                .fileParentPath(fileLibrary.getFileParentPath())
                .fileOrigUrl(fileLibrary.getFileOrigUrl())
                .versionNum(fileLibrary.getVersionNum())
                .delFlag(fileLibrary.getDelFlag())
                .recycleFlag(fileLibrary.getRecycleFlag())
                .fileNum(fileLibrary.getFileNum())
                .libraryFlag(fileLibrary.getLibraryFlag())
                .libraryId(fileLibrary.getLibraryId())
                .libraryType(fileLibrary.getLibraryType())
                .isPublic(fileLibrary.getIsPublic())
                .description(fileLibrary.getDescription())
                .tags(fileLibrary.getTags())
                .sortOrder(fileLibrary.getSortOrder())
                .createBy(fileLibrary.getCreateBy())
                .createTime(fileLibrary.getCreateTime())
                .updateBy(userId)
                .updateTime(LocalDateTime.now())
                .tenantCode(fileLibrary.getTenantCode())
                .remark(fileLibrary.getRemark())
                .cover(fileLibrary.getCover())
                .title(fileLibrary.getTitle())
                .fontSize(fileLibrary.getFontSize())
                .titleBackground(fileLibrary.getTitleBackground())
                .backgroundColor(fileLibrary.getBackgroundColor())
                .backgroundImageUrl(fileLibrary.getBackgroundImageUrl())
                .layout(fileLibrary.getLayout())
                .tabNum(fileLibrary.getTabNum())
                .libraryCategory(fileLibrary.getLibraryCategory())
                .icon(fileLibrary.getIcon())
                .color(fileLibrary.getColor())
                .status(fileLibrary.getStatus())
                .fileExists(1) // 重命名文件时重置为存在，下次查询会验证
                .fileExistsCheckTime(LocalDateTime.now())
                .build();
        
        fileManagerRepository.update(updatedFile);
        
        // 失效缓存
        cacheService.evictCache(fileId);

        // 20261005-chenweihua：发布「文件重命名」领域事件（审计/索引标题变更消费方解耦）
        eventPublisher.publishEvent(new FileRenamedEvent(
                fileId, fileLibrary.getFileName(), newName, userId, LocalDateTime.now()));

        return true;
    }

    // ==================== 20260428 新增方法 ====================

    private static final String DOC_TEMPLATE_DIR = "/tmp/flowengine/templates/";

    /**
     * 20260428-创建Office文档
     * @param request 创建文档请求
     * @param userId 用户ID
     * @param userName 用户名
     * @return 新创建的文件ID
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createOfficeDocument(CreateDocRequest request, String userId, String userName) {
        String fileName = request.getFileName();
        String fileType = request.getFileType();
        Long parentId = request.getParentId();

        // 验证文件名合法性
        if (fileName == null || fileName.trim().isEmpty()) {
            throw new ServiceException("文件名不能为空");
        }
        // 移除非法字符
        fileName = fileName.replaceAll("[/\\\\:*?\"<>|]", "").trim();
        if (fileName.isEmpty()) {
            throw new ServiceException("文件名包含非法字符");
        }

        // 验证文件类型
        if (fileType == null || fileType.trim().isEmpty()) {
            throw new ServiceException("文件类型不能为空");
        }
        String suffix = fileType.startsWith(".") ? fileType.substring(1) : fileType;
        suffix = suffix.toLowerCase();
        if (!suffix.matches("^(docx|xlsx|pptx|txt)$")) {
            throw new ServiceException("不支持的文件类型，仅支持docx/xlsx/pptx/txt");
        }

        // 完整文件名
        String fullFileName = fileName + "." + suffix;

        // 创建保存目录
        String dateDir = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String saveDir = DOC_TEMPLATE_DIR + dateDir + "/";
        fileStorage.ensureDir(saveDir);

        // 生成物理文件名（防止重名）
        String physicalFileName = System.currentTimeMillis() + "_" + ID_RANDOM.nextInt(10000) + "." + suffix;
        String savePath = saveDir + physicalFileName;

        // 复制模板文件
        boolean copied = copyTemplate(suffix, savePath);
        if (!copied) {
            throw new ServiceException("复制模板失败");
        }

        // 获取文件大小
        long fileSize = fileStorage.size(savePath);

        // 生成文件访问路径
        String fileHref = "/fe/file/download/" + dateDir + "/" + physicalFileName;

        // 解析文件类型
        String docFileType = switch (suffix) {
            case "docx" -> "word";
            case "xlsx" -> "excel";
            case "pptx" -> "ppt";
            default -> "text";
        };

        // 保存到数据库
        FileLibrary file = FileLibrary.builder()
                .fileName(fullFileName)
                .fileSize(fileSize)
                .fileType(docFileType)
                .fileSuffix(suffix)
                .fileHref(fileHref)
                .filePath(savePath)
                .fileParentId(parentId)
                // 20261005-陈伟华：层级与父路径按父节点推导，深层子目录不再被记成第 1 层
                .fileFloor(fileOperationHelper.resolveFloor(parentId))
                .fileParentPath(fileOperationHelper.resolveParentPath(parentId))
                .versionNum(1)
                .recycleFlag("0")
                .fileNum(generateFileNum())
                .isPublic("0")
                .delFlag("0")
                .createBy(userId)
                .createTime(LocalDateTime.now())
                .updateBy(userId)
                .updateTime(LocalDateTime.now())
                .build();
        
        FileLibrary savedFile = fileManagerRepository.save(file);

        // 创建者自动拥有所有权限
        FileAuth auth = fileOperationHelper.createOwnerAuth(savedFile.getId(), userId, userName);
        authRepository.save(auth);

        log.info("[CreateDoc] 创建文档成功: id={}, name={}, type={}, parentId={}", savedFile.getId(), fullFileName, suffix, parentId);
        return savedFile.getId();
    }

    /**
     * 20260428-复制模板文件到目标路径
     */
    private boolean copyTemplate(String templateType, String targetPath) {
        try {
            // 优先从classpath读取模板
            String templateResource = "sample/onlyoffice/sample." + templateType;
            ClassPathResource resource = new ClassPathResource(templateResource);

            if (!resource.exists()) {
                // 如果classpath没有模板，则使用POI创建空白文档
                return createBlankDocument(templateType, targetPath);
            }

            try (InputStream inputStream = resource.getInputStream()) {
                fileStorage.write(inputStream, targetPath);
            }
            return true;
        } catch (IOException e) {
            log.warn("[CopyTemplate] 复制模板失败，使用POI创建空白文档: template={}, error={}", templateType, e.getMessage());
            return createBlankDocument(templateType, targetPath);
        }
    }

    /**
     * 20260428-使用Apache POI创建空白Office文档
     */
    private boolean createBlankDocument(String fileType, String targetPath) {
        try {
            switch (fileType.toLowerCase()) {
                case "docx" -> {
                    org.apache.poi.xwpf.usermodel.XWPFDocument document = new org.apache.poi.xwpf.usermodel.XWPFDocument();
                    try (OutputStream out = fileStorage.openOutputStream(targetPath)) {
                        document.write(out);
                    }
                }
                case "xlsx" -> {
                    org.apache.poi.ss.usermodel.Workbook workbook = new org.apache.poi.xssf.usermodel.XSSFWorkbook();
                    workbook.createSheet("Sheet1");
                    try (OutputStream out = fileStorage.openOutputStream(targetPath)) {
                        workbook.write(out);
                    }
                    workbook.close();
                }
                case "pptx" -> {
                    org.apache.poi.xslf.usermodel.XMLSlideShow ppt = new org.apache.poi.xslf.usermodel.XMLSlideShow();
                    ppt.createSlide();
                    try (OutputStream out = fileStorage.openOutputStream(targetPath)) {
                        ppt.write(out);
                    }
                    ppt.close();
                }
                case "txt" -> fileStorage.writeBytes(new byte[0], targetPath);
                default -> {
                    log.error("[CreateBlankDoc] 不支持的文件类型: {}", fileType);
                    return false;
                }
            }
            return true;
        } catch (Exception e) {
            log.error("[CreateBlankDoc] 创建空白文档失败: type={}, path={}", fileType, targetPath, e);
            return false;
        }
    }

    /**
     * 20260428-复制文件
     * @param request 复制请求
     * @param userId 用户ID
     * @param userName 用户名
     * @return 复制结果列表
     * 20260909-chenweihua-重构长方法：拆分copyFiles方法，提取职责到单独方法
     */
    @Transactional(rollbackFor = Exception.class)
    public List<CopyFileResultDTO> copyFiles(CopyFileRequest request, String userId, String userName) {
        List<CopyFileResultDTO> results = new ArrayList<>();
        List<Long> sourceIds = request.getSourceIds();
        Long targetParentId = request.getTargetParentId();

        if (sourceIds == null || sourceIds.isEmpty()) {
            throw new ServiceException("源文件ID列表不能为空");
        }

        // 验证目标目录存在
        validateTargetDirectory(targetParentId);

        for (Long sourceId : sourceIds) {
            CopyFileResultDTO result = copySingleFile(sourceId, targetParentId, userId, userName);
            results.add(result);
        }

        return results;
    }

    /**
     * 20260909-验证目标目录
     */
    private void validateTargetDirectory(Long targetParentId) {
        var targetParent = fileManagerRepository.findById(targetParentId);
        if (targetParent.isEmpty()) {
            throw new ServiceException("目标目录不存在");
        }
        if (!"folder".equals(targetParent.get().getFileType())) {
            throw new ServiceException("目标必须是文件夹");
        }
    }

    /**
     * 20260909-复制单个文件
     */
    private CopyFileResultDTO copySingleFile(Long sourceId, Long targetParentId, String userId, String userName) {
        CopyFileResultDTO result = new CopyFileResultDTO();
        result.setSourceFileId(sourceId);
        
        try {
            var sourceFile = fileManagerRepository.findById(sourceId);
            if (sourceFile.isEmpty()) {
                result.setSuccess(false);
                result.setErrorMessage("源文件不存在");
                return result;
            }

            var sourceFileLibrary = sourceFile.get();

            // 复制物理文件
            String newFilePath = copyPhysicalFile(sourceFileLibrary.getFilePath());
            if (newFilePath == null) {
                result.setSuccess(false);
                result.setErrorMessage("复制物理文件失败");
                return result;
            }

            // 创建新文件记录
            FileLibrary savedNewFile = createNewFileRecord(sourceFileLibrary, newFilePath, targetParentId, userId);

            // 设置权限
            setupFilePermissions(savedNewFile.getId(), sourceFileLibrary.getId(), userId, userName);

            // 设置结果
            setCopyResult(result, savedNewFile, sourceFileLibrary, newFilePath);

            log.info("[CopyFile] 复制成功: sourceId={}, newId={}, name={}", sourceId, savedNewFile.getId(), savedNewFile.getFileName());
        } catch (Exception e) {
            log.error("[CopyFile] 复制文件失败: sourceId={}", sourceId, e);
            result.setSuccess(false);
            result.setErrorMessage("复制失败: " + e.getMessage());
        }
        
        return result;
    }

    /**
     * 20260909-创建新文件记录
     * 20260909-chenweihua-增加缓存失效：复制文件后预填充缓存
     * ✅ 20260910-添加file_exists字段：复制文件时设置file_exists为1
     */
    private FileLibrary createNewFileRecord(FileLibrary sourceFile, String newFilePath, Long targetParentId, String userId) {
        // 生成新的文件名（解决重名问题）
        String newFileName = resolveFileNameConflict(targetParentId, sourceFile.getFileName());

        // 生成访问路径
        String dateDir = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String physicalName = Paths.get(newFilePath).getFileName().toString();
        String fileHref = "/fe/file/download/" + dateDir + "/" + physicalName;

        // 获取文件大小
        long fileSize = fileStorage.size(newFilePath);

        // 创建新文件记录
        FileLibrary newFile = FileLibrary.builder()
                .fileName(newFileName)
                .fileSize(fileSize)
                .fileType(sourceFile.getFileType())
                .fileSuffix(sourceFile.getFileSuffix())
                .fileHref(fileHref)
                .filePath(newFilePath)
                .fileParentId(targetParentId)
                // 20261005-陈伟华：副本落在目标目录下，层级与父路径按目标父节点推导（原为硬编码 1）
                .fileFloor(fileOperationHelper.resolveFloor(targetParentId))
                .fileParentPath(fileOperationHelper.resolveParentPath(targetParentId))
                .versionNum(1)
                .recycleFlag("0")
                .fileNum(generateFileNum())
                .isPublic(sourceFile.getIsPublic())
                .description(sourceFile.getDescription())
                .tags(sourceFile.getTags())
                .delFlag("0")
                .createBy(userId)
                .createTime(LocalDateTime.now())
                .updateBy(userId)
                .updateTime(LocalDateTime.now())
                .fileExists(1) // 复制文件时设置file_exists为1，因为物理文件已成功复制
                .fileExistsCheckTime(LocalDateTime.now())
                .build();
        
        FileLibrary savedNewFile = fileManagerRepository.save(newFile);
        
        // 预填充缓存 - 缓存完整的文件信息
        Map<String, Object> fileDetail = new HashMap<>();
        fileDetail.put("id", savedNewFile.getId());
        fileDetail.put("fileName", savedNewFile.getFileName());
        fileDetail.put("fileSize", savedNewFile.getFileSize());
        fileDetail.put("fileType", savedNewFile.getFileType());
        fileDetail.put("fileSuffix", savedNewFile.getFileSuffix());
        fileDetail.put("fileHref", savedNewFile.getFileHref());
        fileDetail.put("filePath", savedNewFile.getFilePath());
        fileDetail.put("fileParentId", savedNewFile.getFileParentId());
        fileDetail.put("fileFloor", savedNewFile.getFileFloor());
        fileDetail.put("versionNum", savedNewFile.getVersionNum());
        fileDetail.put("recycleFlag", savedNewFile.getRecycleFlag());
        fileDetail.put("fileNum", savedNewFile.getFileNum());
        fileDetail.put("libraryFlag", savedNewFile.getLibraryFlag());
        fileDetail.put("libraryId", savedNewFile.getLibraryId());
        fileDetail.put("isPublic", savedNewFile.getIsPublic());
        fileDetail.put("description", savedNewFile.getDescription());
        fileDetail.put("tags", savedNewFile.getTags());
        fileDetail.put("delFlag", savedNewFile.getDelFlag());
        fileDetail.put("createBy", savedNewFile.getCreateBy());
        fileDetail.put("createTime", savedNewFile.getCreateTime());
        fileDetail.put("updateBy", savedNewFile.getUpdateBy());
        fileDetail.put("updateTime", savedNewFile.getUpdateTime());
        cacheService.cacheFileDetail(savedNewFile.getId(), fileDetail);
        
        return savedNewFile;
    }

    /**
     * 20260909-设置文件权限
     */
    private void setupFilePermissions(Long newFileId, Long sourceFileId, String userId, String userName) {
        // 创建者自动拥有所有权限
        FileAuth auth = fileOperationHelper.createOwnerAuth(newFileId, userId, userName);
        authRepository.save(auth);

        // 复制权限（可选：如果需要保留原权限）
        copyAuthRecords(sourceFileId, newFileId);
    }

    /**
     * 20260909-设置复制结果
     */
    private void setCopyResult(CopyFileResultDTO result, FileLibrary newFile, FileLibrary sourceFile, String newFilePath) {
        result.setSuccess(true);
        result.setNewFileId(newFile.getId());
        result.setNewFileName(newFile.getFileName());
        result.setFileType(sourceFile.getFileType());
        result.setFileSize(fileStorage.size(newFilePath));
        result.setCreateTime(newFile.getCreateTime());
    }

    /**
     * 20260428-复制物理文件到新位置
     */
    private String copyPhysicalFile(String sourcePath) {
        if (sourcePath == null || sourcePath.isEmpty()) {
            return null;
        }

        if (!fileStorage.exists(sourcePath)) {
            log.warn("[CopyPhysicalFile] 源文件不存在: {}", sourcePath);
            return null;
        }

        // 创建保存目录
        String dateDir = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String saveDir = DOC_TEMPLATE_DIR + dateDir + "/";
        fileStorage.ensureDir(saveDir);

        // 生成新文件名
        String originalName = new java.io.File(sourcePath).getName();
        String extension = "";
        int dotIndex = originalName.lastIndexOf('.');
        if (dotIndex > 0) {
            extension = originalName.substring(dotIndex);
        }
        String newFileName = System.currentTimeMillis() + "_" + ID_RANDOM.nextInt(10000) + extension;
        String targetPath = saveDir + newFileName;

        // 复制文件
        try (InputStream in = fileStorage.open(sourcePath)) {
            fileStorage.write(in, targetPath);
            return targetPath;
        } catch (IOException e) {
            log.error("[CopyPhysicalFile] 复制文件失败: {} -> {}", sourcePath, targetPath, e);
            return null;
        }
    }

    /**
     * 20260428-解决文件名冲突
     */
    private String resolveFileNameConflict(Long parentId, String originalName) {
        String baseName = originalName;
        String extension = "";
        int dotIndex = originalName.lastIndexOf('.');
        if (dotIndex > 0) {
            baseName = originalName.substring(0, dotIndex);
            extension = originalName.substring(dotIndex);
        }

        String newName = originalName;
        int counter = 1;
        while (isFileNameExists(parentId, newName)) {
            newName = baseName + "(" + counter + ")" + extension;
            counter++;
            if (counter > 100) {
                // 防止无限循环
                newName = baseName + "_" + System.currentTimeMillis() + extension;
                break;
            }
        }
        return newName;
    }

    /**
     * 20260904-检查文件名是否已存在
     */
    private boolean isFileNameExists(Long parentId, String fileName) {
        List<Map<String, Object>> existingFiles = fileManagerRepository.selectChildFiles(parentId, null, "0");
        for (Map<String, Object> file : existingFiles) {
            String name = (String) file.get("file_name");
            if (fileName.equals(name)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 20260428-复制权限记录
     */
    private void copyAuthRecords(Long sourceFileId, Long newFileId) {
        // 这里可以实现从源文件复制权限到新文件的逻辑
        // 目前只给创建者添加权限，其他权限暂不复制
    }

    // ==================== 20261109 文件副本复制（流程表单模板场景） ====================

    /**
     * 20261109-chenweihua-流程表单模板副本描述固定文案。
     * 副本由「在线文档→选择模板」场景产生，与普通上传文件的描述区分开，便于后续识别清理。
     */
    private static final String COPY_TEMPLATE_DESCRIPTION = "流程表单模板副本";

    /**
     * 20261109-chenweihua-副本文件名的固定标记。
     *
     * <p>为什么要加：副本会落在用户的文件目录里，而副本与原文件<b>同名</b>时，
     * 用户在列表里看到两个一模一样的名字，根本分不清哪个是模板、哪个是原件，
     * 很容易把模板那份删掉导致流程详情打不开。加一个可识别的后缀即可自证身份。</p>
     */
    private static final String COPY_TEMPLATE_NAME_SUFFIX = " (流程模板副本)";

    /**
     * 20261109-chenweihua-复制文件为独立副本。
     *
     * <p>用途：流程步骤配置里「在线文档→选择模板」从文件管理选一个文件作为模板，
     * 模板必须<b>另存一份独立副本</b>，这样原文件以后在文件管理里被删除，模板仍然可用；
     * 流程侧保存副本的 fileId。</p>
     *
     * <p>与 {@link #copyFiles(CopyFileRequest, String, String)} 的区别：</p>
     * <ul>
     *   <li>本方法复制的是<b>真实字节</b>（读源物理文件 → 写新物理文件），不是共享同一份物理文件；</li>
     *   <li>物理落点与 /upload 保持一致（文件管理模块目录 + UUID 物理文件名），
     *       fileHref 由 FileStorage 统一生成，避免各处手工拼路径；</li>
     *   <li>落库统一复用 {@link #saveFile(FeFileUploadDTO, String, String, String, String)}，
     *       自动建 owner 权限、写缓存、预填 fileFloor/fileParentPath。</li>
     * </ul>
     *
     * <p>权限口径：<b>不要求调用者是原文件 owner</b>（模板场景下用户可能选自己共享目录里的文件），
     * 访问权校验由 Controller 侧按「公开 / 有下载权」判定；本方法只负责
     * 文件存在、非文件夹、物理文件可读等业务校验。</p>
     *
     * @param fileId         源文件ID
     * @param targetParentId 副本所在父目录ID（null = 根目录）
     * @param userId         操作者ID（副本归属人）
     * @param userName       操作者姓名
     * @return 副本的新文件ID
     */
    @Transactional(rollbackFor = Exception.class)
    public Long copyFile(Long fileId, Long targetParentId, String userId, String userName) {
        if (fileId == null) {
            throw new ServiceException("文件ID不能为空");
        }
        FileLibrary source = fileManagerRepository.findById(fileId)
                .orElseThrow(() -> new ServiceException("源文件不存在"));
        if (isFolderFileType(source.getFileType())) {
            throw new ServiceException("文件夹不支持复制");
        }
        // 解析源物理文件：filePath 优先，失效时按 fileHref 反推；解析不出即不可复制
        String physicalSrc = fileStorage.resolvePhysicalPath(source.getFilePath(), source.getFileHref());
        if (physicalSrc == null) {
            physicalSrc = fileStorage.resolvePhysicalPath(null, source.getFileHref());
        }
        if (physicalSrc == null || !fileStorage.exists(physicalSrc)) {
            throw new ServiceException("源文件物理文件不存在，无法复制");
        }

        String suffix = resolveCopySuffix(source);
        String saveDir = fileStorage.ensureDirectory(FileStorage.MODULE_FILEMANAGER);
        String savedName = UUID.randomUUID() + "." + suffix;
        String savePath = saveDir + savedName;
        // 真正复制字节：源物理文件 → 新物理文件，副本与原文件互不影响
        try (InputStream in = fileStorage.open(physicalSrc)) {
            fileStorage.write(in, savePath);
        } catch (Exception e) {
            // 复制中断可能留下半截文件，一并清理
            deleteCopyPhysicalFile(savePath);
            log.error("[CopyFile] 复制物理文件失败: fileId={}, src={}", fileId, physicalSrc, e);
            throw new ServiceException("复制物理文件失败: " + e.getMessage());
        }

        // 新记录的 fileHref 与 /upload 口径一致，由 FileStorage 统一生成
        String fileHref = fileStorage.buildRelativePath(FileStorage.MODULE_FILEMANAGER, savedName);
        FeFileUploadDTO dto = new FeFileUploadDTO();
        // 副本逻辑文件名带固定标记并做重名消解，避免与原文件同名导致用户误删模板
        dto.setFileName(resolveCopyFileName(targetParentId, source.getFileName(), userId));
        // 20261109-chenweihua：文件大小取**副本的真实字节数**，不用源记录里的旧值。
        // 源记录的 size 可能与物理文件对不上（历史数据、外部导入），
        // 照抄会把错误的大小带到副本上，列表里显示的大小也是错的。
        dto.setFileSize(fileStorage.size(savePath));
        dto.setFileType(source.getFileType());
        dto.setFileSuffix(suffix);
        dto.setFileParentId(targetParentId);
        dto.setIsPublic("0");
        dto.setDescription(COPY_TEMPLATE_DESCRIPTION);
        dto.setTags(null);

        try {
            Long newFileId = saveFile(dto, fileHref, savePath, userId, userName);
            log.info("[CopyFile] 文件复制成功: sourceId={}, newId={}, fileName={}, parentId={}",
                    fileId, newFileId, dto.getFileName(), targetParentId);
            return newFileId;
        } catch (ServiceException se) {
            // 落库失败：删除刚写入的物理文件，避免孤儿文件与磁盘泄漏
            deleteCopyPhysicalFile(savePath);
            log.error("[CopyFile] 复制文件失败: fileId={}", fileId, se);
            throw se;
        } catch (Exception e) {
            deleteCopyPhysicalFile(savePath);
            log.error("[CopyFile] 复制文件失败: fileId={}", fileId, e);
            throw new ServiceException("复制失败: " + e.getMessage());
        }
    }

    /**
     * 20261109-chenweihua-判定是否为文件夹。
     *
     * <p>为什么两种取值都要认：库里目录实际存的是 {@code folder}，但旧系统遗留数据存的是
     * {@code dir}（前端 filemanager/index.vue 的 FOLDER_FILE_TYPES 也是这么兼容的）。
     * 只认一种 ⇒ 另一种的目录会被当成普通文件，复制出一个"名为目录的文件"。</p>
     */
    private boolean isFolderFileType(String fileType) {
        return "folder".equals(fileType) || "dir".equals(fileType);
    }

    /**
     * 20261109-chenweihua-推导副本的逻辑文件名。
     *
     * <p>规则：原文件名 + " (流程模板副本)"；若目录里已存在同名副本，追加 " (1)"、" (2)" …。</p>
     *
     * <p><b>为什么自己查目录而不复用 {@link #resolveFileNameConflict}</b>：那个方法的
     * {@code isFileNameExists} 传了 userId=null，SQL 里的 {@code create_by = null} 恒不成立，
     * 查出来永远是空列表 ⇒ 重名检测形同虚设；而且 {@code selectChildFiles} 的
     * {@code file_parent_id = #{parentId}} 在 parentId 为 null（根目录）时同样恒不成立。
     * 这里按真实 userId、区分根目录/子目录分别查询，才是有效的重名检测。</p>
     */
    private String resolveCopyFileName(Long parentId, String originalName, String userId) {
        String base = (originalName == null || originalName.trim().isEmpty() ? "未命名文件" : originalName.trim())
                + COPY_TEMPLATE_NAME_SUFFIX;
        List<Map<String, Object>> existing = parentId == null
                ? fileManagerRepository.selectRootFiles(userId, "0")
                : fileManagerRepository.selectChildFiles(parentId, userId, "0");
        Set<String> names = new HashSet<>();
        for (Map<String, Object> file : existing) {
            Object name = file.get("fileName");
            if (name == null) {
                name = file.get("file_name");
            }
            if (name != null) {
                names.add(String.valueOf(name));
            }
        }
        if (!names.contains(base)) {
            return base;
        }
        int dotIndex = base.lastIndexOf('.');
        String namePart = dotIndex > 0 ? base.substring(0, dotIndex) : base;
        String extPart = dotIndex > 0 ? base.substring(dotIndex) : "";
        for (int i = 1; i <= 100; i++) {
            String candidate = namePart + " (" + i + ")" + extPart;
            if (!names.contains(candidate)) {
                return candidate;
            }
        }
        return namePart + "_" + System.currentTimeMillis() + extPart;
    }

    /**
     * 20261109-chenweihua-副本落库失败时清理已写入的物理文件，失败仅告警不影响业务结果。
     */
    private void deleteCopyPhysicalFile(String savePath) {
        try {
            fileStorage.delete(savePath);
        } catch (Exception cleanupEx) {
            log.warn("[CopyFile] 清理失败文件 {} 异常: {}", savePath, cleanupEx.getMessage());
        }
    }

    /**
     * 20261109-chenweihua-推导副本物理文件后缀。
     *
     * <p>口径：优先取原记录的 fileSuffix；为空时按原文件名推断；<b>多段后缀只取最后一段</b>
     * （"tar.gz" → "gz"）；最终过滤掉非字母数字字符，兜底为 "tmp"。</p>
     *
     * <p><b>为什么必须只取最后一段</b>：物理文件名固定是 {@code <uuid>.<suffix>}，
     * 若 suffix 自身还带点（"doc.x"）会拼成 {@code uuid..docx}，多一个点；
     * 若直接拼接 "tar.gz" 则是 {@code uuid.tar.gz}，下载时按后缀识别文件类型会认成 "gz"，
     * 与原文件类型对不上。而原来那版 {@code replaceAll("[^a-z0-9]", "")} 是"删点不分段"，
     * 会把 "tar.gz" 直接拼成 "targz" —— 扩展名失真。</p>
     */
    private String resolveCopySuffix(FileLibrary source) {
        String raw = source.getFileSuffix();
        if (raw == null || raw.trim().isEmpty()) {
            raw = extractExtensionFromName(source.getFileName());
        }
        // 只保留最后一段扩展名
        int dotIndex = raw.lastIndexOf('.');
        if (dotIndex >= 0) {
            raw = raw.substring(dotIndex + 1);
        }
        String cleaned = raw.trim().toLowerCase().replaceAll("[^a-z0-9]", "");
        return cleaned.isEmpty() ? "tmp" : cleaned;
    }

    /**
     * 20261109-chenweihua-从文件名里取扩展名（不含点），没有扩展名返回空串。
     */
    private String extractExtensionFromName(String fileName) {
        if (fileName == null) {
            return "";
        }
        int dotIndex = fileName.lastIndexOf('.');
        return dotIndex > 0 && dotIndex < fileName.length() - 1 ? fileName.substring(dotIndex + 1) : "";
    }

    private String generateFileNum() {
        return "FE" + System.currentTimeMillis() + IdUtil.fastSimpleUUID().substring(0, 6).toUpperCase();
    }

    // ==================== 20260428 文件管理扩展接口 ====================

    /**
     * 20260428-更新文件置顶状态
     * @param fileId 文件ID
     * @param isTop 是否置顶 (0=取消置顶, 1=置顶)
     * @param userId 操作者ID
     * @return 是否成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean updateFileTop(Long fileId, String isTop, String userId) {
        if (fileId == null) {
            throw new ServiceException("文件ID不能为空");
        }
        if (!"0".equals(isTop) && !"1".equals(isTop)) {
            throw new ServiceException("isTop参数无效，只支持0或1");
        }

        var file = fileManagerRepository.findById(fileId);
        if (file.isEmpty()) {
            throw new ServiceException("文件不存在");
        }

        // ✅ R2-C 审计 C-05：置顶/取消置顶前校验文件归属，非所有者拒绝
        requireFileOwner(fileId, userId);

        int rows = fileManagerRepository.updateFileTop(fileId, isTop, userId);
        log.info("[UpdateTop] 更新置顶状态: fileId={}, isTop={}, rows={}", fileId, isTop, rows);
        return rows > 0;
    }

    /**
     * 20260428-增加文件下载次数
     * @param fileId 文件ID
     * @return 是否成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean incrementDownloadCount(Long fileId) {
        if (fileId == null) {
            throw new ServiceException("文件ID不能为空");
        }

        var file = fileManagerRepository.findById(fileId);
        if (file.isEmpty()) {
            throw new ServiceException("文件不存在");
        }

        int rows = fileManagerRepository.incrementDownloadCount(fileId);
        log.info("[UpdateDownload] 增加下载次数: fileId={}, rows={}", fileId, rows);
        return rows > 0;
    }

    /**
     * 20260428-更新文件版本号
     * @param fileId 文件ID
     * @param userId 操作者ID
     * @return 新的版本号
     */
    @Transactional(rollbackFor = Exception.class)
    public Integer iterationFileVersionNum(Long fileId, String userId) {
        if (fileId == null) {
            throw new ServiceException("文件ID不能为空");
        }

        var file = fileManagerRepository.findById(fileId);
        if (file.isEmpty()) {
            throw new ServiceException("文件不存在");
        }

        // ✅ R2-C 审计 C-06：迭代版本号前校验文件归属，非所有者拒绝
        requireFileOwner(fileId, userId);

        var fileLibrary = file.get();
        int currentVersion = fileLibrary.getVersionNum() != null ? fileLibrary.getVersionNum() : 0;
        int newVersion = currentVersion + 1;

        int rows = fileManagerRepository.updateVersionNum(fileId, newVersion, userId);
        log.info("[UpdateVersion] 迭代版本号: fileId={}, oldVersion={}, newVersion={}, rows={}", 
            fileId, currentVersion, newVersion, rows);
        
        if (rows > 0) {
            return newVersion;
        }
        return currentVersion;
    }

    /**
     * 20260603-清空回收站（一键清空当前用户删除的文件）
     * @param userId 用户ID
     * @param isAdmin 是否为管理员（管理员可清空所有用户的回收站）
     * @return 清空的文件数量
     * 20260909-chenweihua-重构长方法：拆分emptyRecycle方法，提取职责到单独方法
     */
    @Transactional(rollbackFor = Exception.class)
    public int emptyRecycle(String userId, boolean isAdmin) {
        // 1. 查询回收站中的所有文件
        List<Map<String, Object>> recycleList = getRecycleList(userId, isAdmin);

        if (recycleList == null || recycleList.isEmpty()) {
            log.info("[EmptyRecycle] 回收站为空，无需清空: userId={}, isAdmin={}", userId, isAdmin);
            return 0;
        }

        // 2. 收集物理路径，事务提交后再删（20261115-chenweihua：P0-12 事务内删物理文件回滚后不可恢复）
        List<String> physicalPaths = collectPhysicalPathsFromRecycle(recycleList);

        // 3. 收集所有文件ID
        List<Long> fileIds = extractFileIds(recycleList);

        // 4. 从文件表中批量删除记录
        if (!fileIds.isEmpty()) {
            fileManagerRepository.batchDeleteByIds(fileIds);
        }

        // 5. 清空回收站表（按用户或全部）
        clearRecycleRecords(userId, isAdmin);

        deletePhysicalAfterCommit(physicalPaths);

        log.info("[EmptyRecycle] 清空回收站完成: userId={}, isAdmin={}, 物理文件数={}, 数据库记录数={}",
            userId, isAdmin, physicalPaths.size(), recycleList.size());

        return recycleList.size();
    }

    /**
     * 20260909-获取回收站文件列表
     */
    private List<Map<String, Object>> getRecycleList(String userId, boolean isAdmin) {
        return isAdmin
            ? recycleRepository.selectAllRecycleRecords()
            : recycleRepository.selectRecycleListByUser(userId, 0, Integer.MAX_VALUE);
    }

    /**
     * 20260909-收集回收站中的物理文件路径
     * 20261115-chenweihua：P0-12 由「立即删除」改为「收集路径」，删除时机交给事务提交后
     */
    private List<String> collectPhysicalPathsFromRecycle(List<Map<String, Object>> recycleList) {
        List<String> paths = new ArrayList<>();
        for (Map<String, Object> recycle : recycleList) {
            String filePath = (String) recycle.get("filePath");
            if (filePath != null && !filePath.isEmpty()) {
                paths.add(filePath);
            }
        }
        return paths;
    }

    /**
     * 20260909-提取文件ID列表
     */
    private List<Long> extractFileIds(List<Map<String, Object>> recycleList) {
        return recycleList.stream()
            .map(r -> r.get("fileId") != null ? ((Number) r.get("fileId")).longValue() : null)
            .filter(id -> id != null)
            .toList();
    }

    /**
     * 20260909-清空回收站记录
     */
    private void clearRecycleRecords(String userId, boolean isAdmin) {
        if (isAdmin) {
            recycleRepository.deleteAllRecycleRecords();
        } else {
            recycleRepository.deleteAllByUserId(userId);
        }
    }

    /**
     * 20261005-chenweihua-P0-4 归属断言：文件必须属于当前操作者，否则抛 ServiceException。
     * 用于 moveToRecycle / permanentDelete / moveFile / renameFile，
     * 杜绝任意登录用户通过 fileId 操作他人文件（原实现完全不校验归属）。
     * 文件不存在时返回 null，由调用方按原语义处理（跳过或失败）。
     */
    private FileLibrary requireFileOwner(Long fileId, String userId) {
        var file = fileManagerRepository.findById(fileId);
        if (file.isEmpty()) {
            return null;
        }
        FileLibrary fileLibrary = file.get();
        String owner = String.valueOf(fileLibrary.getCreateBy());
        if (!userId.equals(owner)) {
            throw new ServiceException("无权操作该文件");
        }
        return fileLibrary;
    }

    /**
     * 20260603-删除物理文件
     * @param filePath 物理文件路径
     * @return 是否删除成功
     */
    private boolean deletePhysicalFile(String filePath) {
        try {
            if (fileStorage.exists(filePath)) {
                boolean deleted = fileStorage.delete(filePath);
                if (deleted) {
                    log.debug("[DeletePhysicalFile] 删除物理文件成功: {}", filePath);
                } else {
                    log.warn("[DeletePhysicalFile] 删除物理文件失败（可能被其他进程占用）: {}", filePath);
                }
                return deleted;
            } else {
                log.debug("[DeletePhysicalFile] 物理文件不存在（可能已被删除）: {}", filePath);
                return true;
            }
        } catch (Exception e) {
            log.error("[DeletePhysicalFile] 删除物理文件异常: {}", filePath, e);
            return false;
        }
    }

    /**
     * 20260904-获取文件信息用于预览
     * @param fileId 文件ID
     * @return 文件信息 (filePath, fileName, fileSuffix, fileType)
     */
    public Map<String, Object> getFileForPreview(Long fileId) {
        if (fileId == null) {
            throw new ServiceException("文件ID不能为空");
        }
        
        var file = fileManagerRepository.findById(fileId);
        if (file.isEmpty()) {
            return null;
        }
        
        var fileLibrary = file.get();
        return Map.of(
                "filePath", fileLibrary.getFilePath(),
                "fileName", fileLibrary.getFileName(),
                "fileSuffix", fileLibrary.getFileSuffix(),
                "fileType", fileLibrary.getFileType(),
                "fileSize", fileLibrary.getFileSize(),
                "fileHref", fileLibrary.getFileHref()
        );
    }

    // ==================== 20260603 删除进度查询（完整版） ====================

    /**
     * 20260603-获取删除任务进度（完整版）
     * 对应j系统 getDeleteProgress()
     *
     * @param taskId 任务ID
     * @return 任务信息，包含进度详情
     */
    public Map<String, Object> getDeleteProgress(String taskId) {
        if (taskId == null || taskId.isEmpty()) {
            log.warn("[getDeleteProgress] taskId为空");
            return null;
        }
        Map<String, Object> task = asyncTaskRepository.selectByTaskId(taskId);
        if (task == null) {
            log.warn("[getDeleteProgress] 任务不存在: taskId={}", taskId);
        }
        return task;
    }

    /**
     * 20260603-取消删除任务
     * 只能取消pending状态的任务
     *
     * @param taskId 任务ID
     * @return 是否取消成功
     */
    public boolean cancelDeleteTask(String taskId) {
        if (taskId == null || taskId.isEmpty()) {
            log.warn("[cancelDeleteTask] taskId为空");
            return false;
        }

        Map<String, Object> task = asyncTaskRepository.selectByTaskId(taskId);
        if (task == null) {
            log.warn("[cancelDeleteTask] 任务不存在: taskId={}", taskId);
            return false;
        }

        // 只能取消pending状态的任务
        if (!"pending".equals(task.get("status"))) {
            log.warn("[cancelDeleteTask] 任务无法取消（非pending状态）: taskId={}, status={}", taskId, task.get("status"));
            return false;
        }

        int updated = asyncTaskRepository.updateStatus(taskId, "cancelled");
        if (updated > 0) {
            log.info("[cancelDeleteTask] 任务已取消: taskId={}", taskId);
            return true;
        }
        return false;
    }

    // ==================== 20260603 异步删除任务（对应对j系统 asyncDelToRecycle） ====================

    /**
     * 20260603-创建异步删除任务
     * 对应j系统 AsyncDeleteService.createDeleteTask()
     *
     * @param paths 文件路径列表
     * @return 任务ID
     */
    public String createAsyncDeleteTask(List<String> paths) throws com.fasterxml.jackson.core.JsonProcessingException {
        // 生成唯一任务ID
        String taskId = "task_delete_" + System.currentTimeMillis() + "_" + IdUtil.fastSimpleUUID().substring(0, 8);

        // 创建任务记录
        Map<String, Object> task = new HashMap<>();
        task.put("taskId", taskId);
        task.put("taskType", "delete");
        task.put("taskName", "异步删除任务");
        task.put("status", "pending");
        task.put("totalCount", paths.size());
        task.put("processedCount", 0);
        task.put("failedCount", 0);
        task.put("params", objectMapper.writeValueAsString(paths));
        task.put("createBy", "system");
        task.put("createTime", java.time.LocalDateTime.now());

        asyncTaskRepository.insert(task);

        log.info("[createAsyncDeleteTask] 创建异步删除任务: taskId={}, 文件数量={}", taskId, paths.size());

        // 异步执行删除任务
        executeAsyncDeleteTask(taskId, paths);

        return taskId;
    }

    /**
     * 20260603-异步执行删除任务（对应对j系统 executeDeleteTaskAsync）
     * 根据文件数量动态调整批量大小和休眠时间
     *
     * @param taskId 任务ID
     * @param paths 文件路径列表
     */
    @org.springframework.scheduling.annotation.Async("fileManagerTaskExecutor")
    public void executeAsyncDeleteTask(String taskId, List<String> paths) {
        try {
            // 更新状态为处理中
            asyncTaskRepository.updateStatus(taskId, "processing");
            asyncTaskRepository.updateProgress(taskId, 0, 0);
            log.info("[executeAsyncDeleteTask] 开始执行异步删除任务: taskId={}", taskId);

            int totalCount = paths.size();
            int processedCount = 0;
            int failedCount = 0;

            // 根据文件数量动态调整批量大小和休眠时间
            int batchSize;
            int sleepTime;
            if (totalCount >= 1000) {
                batchSize = 100;
                sleepTime = 80;
            } else if (totalCount >= 500) {
                batchSize = 80;
                sleepTime = 100;
            } else if (totalCount >= 100) {
                batchSize = 50;
                sleepTime = 120;
            } else {
                batchSize = 30;
                sleepTime = 150;
            }

            log.info("[executeAsyncDeleteTask] 删除任务配置: 文件数={}, 批量大小={}, 休眠时间={}ms",
                    totalCount, batchSize, sleepTime);

            // 分批处理
            for (int i = 0; i < totalCount; i += batchSize) {
                int endIndex = Math.min(i + batchSize, totalCount);
                List<String> batch = paths.subList(i, endIndex);

                try {
                    // 批量删除到回收站（这里通过文件ID批量处理）
                    for (String path : batch) {
                        try {
                            moveFileToRecycleByPath(path);
                            processedCount++;
                        } catch (Exception e) {
                            failedCount++;
                            log.error("[executeAsyncDeleteTask] 删除文件失败: path={}, error={}", path, e.getMessage());
                        }
                    }
                } catch (Exception e) {
                    failedCount += batch.size();
                    log.error("[executeAsyncDeleteTask] 批次删除失败: taskId={}, error={}", taskId, e.getMessage());
                }

                // 更新进度
                asyncTaskRepository.updateProgress(taskId, processedCount, failedCount);

                // 动态休眠，避免占用过多资源
                if (i + batchSize < totalCount) {
                    try {
                        Thread.sleep(sleepTime);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        log.warn("[executeAsyncDeleteTask] 任务被中断: taskId={}", taskId);
                        break;
                    }
                }
            }

            // 标记完成
            asyncTaskRepository.updateStatus(taskId, "completed");
            log.info("[executeAsyncDeleteTask] 异步删除任务完成: taskId={}, 成功={}, 失败={}",
                    taskId, processedCount, failedCount);

        } catch (Exception e) {
            // 标记失败
            asyncTaskRepository.updateStatus(taskId, "failed");
            asyncTaskRepository.updateErrorMsg(taskId, e.getMessage());
            log.error("[executeAsyncDeleteTask] 异步删除任务失败: taskId={}, error={}", taskId, e.getMessage(), e);
        }
    }

    /**
     * 20260904-根据文件路径移动文件到回收站
     *
     * @param path 文件路径
     */
    private void moveFileToRecycleByPath(String path) {
        if (StrUtil.isEmpty(path)) {
            return;
        }
        
        var file = fileManagerRepository.selectByFileHref(path);
        if (file.isPresent()) {
            var fileLibrary = file.get();
            if (!"1".equals(fileLibrary.getRecycleFlag())) {
                moveToRecycle(List.of(fileLibrary.getId()), fileLibrary.getCreateBy());
            }
        }
    }

    /**
     * 更新文件排序（仅更新 sortOrder / updateBy / updateTime）
     * 开发时间：2026-09-11
     * 作者：chenweihua
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean updateSortOrder(Long fileId, Integer sortOrder, String userId) {
        if (fileId == null || fileId <= 0) {
            log.warn("[UpdateSortOrder] 无效的文件ID: {}", fileId);
            return false;
        }
        if (sortOrder == null || sortOrder < 0) {
            log.warn("[UpdateSortOrder] 无效的排序值: {}, fileId: {}", sortOrder, fileId);
            return false;
        }
        if (StrUtil.isEmpty(userId)) {
            log.warn("[UpdateSortOrder] 用户ID为空");
            return false;
        }
        if (fileManagerRepository.findById(fileId).isEmpty()) {
            log.warn("[UpdateSortOrder] 文件不存在: fileId={}", fileId);
            return false;
        }
        int rows = fileManagerRepository.updateSortOrder(fileId, sortOrder, userId, LocalDateTime.now());
        if (rows <= 0) {
            log.warn("[UpdateSortOrder] 更新失败: fileId={}", fileId);
            return false;
        }
        log.info("[UpdateSortOrder] 更新排序成功: fileId={}, sortOrder={}, operator={}", fileId, sortOrder, userId);
        return true;
    }
}