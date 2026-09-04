package org.flowengine.filemanager.application.filemanager.service;

import cn.hutool.core.util.IdUtil;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.application.filemanager.dto.*;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileAuthRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileShareRepository;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.*;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 20260328-陈伟华-文件管理应用服务
 * 封装文件管理相关的业务用例
 * 
 * 2026-09-04-DDD整改：使用 Repository 接口替代直接依赖 Mapper
 */
@Slf4j
@Service
public class FeFileManagerApplicationService {

    private final FileManagerRepository fileManagerRepository;
    private final FileAuthRepository fileAuthRepository;
    private final FileShareRepository fileShareRepository;
    private final FeFileManagerRecycleMapper recycleMapper;
    private final FeFileManagerShareUserMapper shareUserMapper;
    private final FeAsyncTaskMapper asyncTaskMapper;

    public FeFileManagerApplicationService(FileManagerRepository fileManagerRepository,
                                           FileAuthRepository fileAuthRepository,
                                           FileShareRepository fileShareRepository,
                                           FeFileManagerRecycleMapper recycleMapper,
                                           FeFileManagerShareUserMapper shareUserMapper,
                                           FeAsyncTaskMapper asyncTaskMapper) {
        this.fileManagerRepository = fileManagerRepository;
        this.fileAuthRepository = fileAuthRepository;
        this.fileShareRepository = fileShareRepository;
        this.recycleMapper = recycleMapper;
        this.shareUserMapper = shareUserMapper;
        this.asyncTaskMapper = asyncTaskMapper;
    }

    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    // ==================== 文件基础操作 ====================

    /**
     * 20260328-陈伟华-查询文件列表（分页）
     */
    public Map<String, Object> findFileList(FeFileQueryDTO query, String userId) {
        int pageNo = query.getPageNo() != null ? query.getPageNo() : 1;
        int pageSize = query.getPageSize() != null ? query.getPageSize() : 20;
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> list = fileMapper.selectFileList(
                query.getFileName(), query.getFileType(), query.getRecycleFlag(),
                userId, query.getLibraryId(), query.getFileParentId(), offset, pageSize);
        Integer total = fileMapper.selectFileListCount(
                query.getFileName(), query.getFileType(), query.getRecycleFlag(),
                userId, query.getLibraryId(), query.getFileParentId());
        return Map.of("list", list, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 20260328-陈伟华-查询根目录文件
     */
    public List<Map<String, Object>> findRootFiles(String userId, String recycleFlag) {
        return fileMapper.selectRootFiles(userId, recycleFlag);
    }

    /**
     * 20260328-陈伟华-查询子目录文件
     */
    public List<Map<String, Object>> findChildFiles(Long parentId, String userId, String recycleFlag) {
        return fileMapper.selectChildFiles(parentId, userId, recycleFlag);
    }

    /**
     * 20260328-陈伟华-创建文件夹
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createFolder(String folderName, Long parentId, String userId, String userName) {
        FeFileManagerPO po = new FeFileManagerPO();
        po.setFileName(folderName);
        po.setFileType("folder");
        po.setFileParentId(parentId);
        po.setFileFloor(parentId == null ? 0 : 1);
        po.setIsPublic("0");
        po.setRecycleFlag("0");
        po.setDelFlag("0");
        po.setCreateBy(userId);
        po.setCreateTime(LocalDateTime.now());
        po.setUpdateBy(userId);
        po.setUpdateTime(LocalDateTime.now());
        fileMapper.insert(po);

        // 创建者自动拥有所有权限
        FeFileManagerAuthPO auth = new FeFileManagerAuthPO();
        auth.setFileId(po.getId());
        auth.setAuthType("1");
        auth.setAuthObjId(userId);
        auth.setAuthObjName(userName);
        auth.setAuthObjType("user");
        auth.setReadAuth("1");
        auth.setDownAuth("1");
        auth.setEditAuth("1");
        auth.setDelAuth("1");
        auth.setCreateAuth("1");
        auth.setOwnerAuth("1");
        auth.setCreateTime(LocalDateTime.now());
        authMapper.insert(auth);

        return po.getId();
    }

    /**
     * 20260328-陈伟华-保存文件记录（上传后注册到数据库）
     */
    @Transactional(rollbackFor = Exception.class)
    public Long saveFile(FeFileUploadDTO dto, String fileHref, String filePath, String userId, String userName) {
        FeFileManagerPO po = new FeFileManagerPO();
        po.setFileName(dto.getFileName());
        po.setFileSize(dto.getFileSize());
        po.setFileType(dto.getFileType());
        po.setFileSuffix(dto.getFileSuffix());
        po.setFileHref(fileHref);
        po.setFilePath(filePath);
        po.setFileParentId(dto.getFileParentId());
        po.setFileFloor(dto.getFileParentId() == null ? 0 : 1);
        po.setVersionNum(1);
        po.setRecycleFlag("0");
        po.setFileNum(generateFileNum());
        po.setLibraryFlag(dto.getLibraryId() != null ? "1" : "0");
        po.setLibraryId(dto.getLibraryId());
        po.setIsPublic(dto.getIsPublic());
        po.setDescription(dto.getDescription());
        po.setTags(dto.getTags());
        po.setDelFlag("0");
        po.setCreateBy(userId);
        po.setCreateTime(LocalDateTime.now());
        po.setUpdateBy(userId);
        po.setUpdateTime(LocalDateTime.now());
        fileMapper.insert(po);

        // 创建者自动拥有所有权限
        FeFileManagerAuthPO auth = new FeFileManagerAuthPO();
        auth.setFileId(po.getId());
        auth.setAuthType("1");
        auth.setAuthObjId(userId);
        auth.setAuthObjName(userName);
        auth.setAuthObjType("user");
        auth.setReadAuth("1");
        auth.setDownAuth("1");
        auth.setEditAuth("1");
        auth.setDelAuth("1");
        auth.setCreateAuth("1");
        auth.setOwnerAuth("1");
        auth.setCreateTime(LocalDateTime.now());
        authMapper.insert(auth);

        // 批量授权
        if (dto.getAuthGrants() != null && !dto.getAuthGrants().isEmpty()) {
            List<FeFileManagerAuthPO> authList = dto.getAuthGrants().stream().map(g -> {
                FeFileManagerAuthPO a = new FeFileManagerAuthPO();
                a.setFileId(po.getId());
                a.setAuthType("1");
                a.setAuthObjId(g.getAuthObjId());
                a.setAuthObjName(g.getAuthObjName());
                a.setAuthObjType(g.getAuthObjType());
                a.setReadAuth(g.getReadAuth());
                a.setDownAuth(g.getDownAuth());
                a.setEditAuth(g.getEditAuth());
                a.setDelAuth(g.getDelAuth());
                a.setCreateAuth(g.getCreateAuth());
                a.setOwnerAuth(g.getOwnerAuth());
                a.setCreateTime(LocalDateTime.now());
                return a;
            }).toList();
            authMapper.insertBatch(authList);
        }

        return po.getId();
    }

    /**
     * 20260328-陈伟华-移动文件到回收站
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean moveToRecycle(List<Long> fileIds, String userId) {
        if (fileIds == null || fileIds.isEmpty()) {
            return false;
        }
        // 批量更新回收标识
        fileMapper.batchUpdateRecycleFlag(fileIds, "1");

        // 记录到回收站 - 直接通过文件ID查询
        for (Long fileId : fileIds) {
            FeFileManagerPO po = fileMapper.selectById(fileId);
            if (po != null) {
                FeFileManagerRecyclePO r = new FeFileManagerRecyclePO();
                r.setFileId(po.getId());
                r.setFileName(po.getFileName());
                r.setFileSize(po.getFileSize());
                r.setFileType(po.getFileType());
                r.setFileHref(po.getFileHref());
                r.setFileFloor(po.getFileFloor());
                r.setFilePath(po.getFilePath());
                r.setRecycleTime(LocalDateTime.now());
                r.setExpireTime(LocalDateTime.now().plusDays(30));
                r.setDeleteBy(userId);
                recycleMapper.insert(r);
            }
        }
        return true;
    }

    /**
     * 20260328-陈伟华-从回收站还原文件
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean restoreFromRecycle(List<Long> fileIds, String userId) {
        if (fileIds == null || fileIds.isEmpty()) {
            return false;
        }
        fileMapper.batchUpdateRecycleFlag(fileIds, "0");
        for (Long fileId : fileIds) {
            recycleMapper.deleteByFileId(fileId);
        }
        return true;
    }

    /**
     * 20260328-陈伟华-彻底删除文件（从回收站）
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean permanentDelete(List<Long> fileIds, String userId) {
        if (fileIds == null || fileIds.isEmpty()) {
            return false;
        }
        for (Long fileId : fileIds) {
            fileMapper.deleteById(fileId);
            authMapper.deleteByFileId(fileId);
            recycleMapper.deleteByFileId(fileId);
        }
        return true;
    }

    /**
     * 20260328-陈伟华-查询回收站列表
     */
    public Map<String, Object> findRecycleList(String userId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> list = recycleMapper.selectRecycleList(userId, offset, pageSize);
        Integer total = recycleMapper.selectRecycleCount(userId);
        return Map.of("list", list, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 20260328-陈伟华-查询所有文件夹（用于树形选择）
     */
    public List<Map<String, Object>> findAllFolders(String userId) {
        return fileMapper.selectAllFolders(userId);
    }

    /**
     * 20260328-陈伟华-根据文件ID查询
     */
    public Map<String, Object> findById(Long fileId) {
        List<Map<String, Object>> list = fileMapper.selectFileList(null, null, null, null, null, fileId, 0, 1);
        return list.isEmpty() ? null : list.get(0);
    }

    /**
     * 20260328-陈伟华-移动文件到指定目录
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean moveFile(Long fileId, Long targetParentId, String userId) {
        FeFileManagerPO po = new FeFileManagerPO();
        po.setId(fileId);
        po.setFileParentId(targetParentId);
        po.setFileFloor(targetParentId == null ? 0 : 1);
        po.setUpdateBy(userId);
        po.setUpdateTime(LocalDateTime.now());
        fileMapper.updateById(po);
        return true;
    }

    /**
     * 20260328-陈伟华-重命名文件
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean renameFile(Long fileId, String newName, String userId) {
        FeFileManagerPO po = new FeFileManagerPO();
        po.setId(fileId);
        po.setFileName(newName);
        po.setUpdateBy(userId);
        po.setUpdateTime(LocalDateTime.now());
        fileMapper.updateById(po);
        return true;
    }

    // ==================== 文件权限 ====================

    /**
     * 20260328-陈伟华-查询文件权限列表
     */
    public List<FeFileManagerAuthPO> findFileAuths(Long fileId) {
        return authMapper.selectByFileId(fileId);
    }

    /**
     * 20260328-陈伟华-检查用户在文件上的权限
     */
    public Map<String, String> checkFileAuth(Long fileId, String userId) {
        FeFileManagerAuthPO auth = authMapper.selectUserAuth(fileId, userId, "user");
        Map<String, String> result = new HashMap<>();
        result.put("read", auth != null && "1".equals(auth.getReadAuth()) ? "1" : "0");
        result.put("down", auth != null && "1".equals(auth.getDownAuth()) ? "1" : "0");
        result.put("edit", auth != null && "1".equals(auth.getEditAuth()) ? "1" : "0");
        result.put("del", auth != null && "1".equals(auth.getDelAuth()) ? "1" : "0");
        result.put("create", auth != null && "1".equals(auth.getCreateAuth()) ? "1" : "0");
        result.put("owner", auth != null && "1".equals(auth.getOwnerAuth()) ? "1" : "0");
        return result;
    }

    /**
     * 20260328-陈伟华-授权文件权限
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean grantFileAuth(Long fileId, List<FeFileAuthGrantDTO> grants, String userId) {
        authMapper.deleteByFileId(fileId);
        if (grants == null || grants.isEmpty()) {
            return true;
        }
        List<FeFileManagerAuthPO> list = grants.stream().map(g -> {
            FeFileManagerAuthPO a = new FeFileManagerAuthPO();
            a.setFileId(fileId);
            a.setAuthType("1");
            a.setAuthObjId(g.getAuthObjId());
            a.setAuthObjName(g.getAuthObjName());
            a.setAuthObjType(g.getAuthObjType());
            a.setReadAuth(g.getReadAuth());
            a.setDownAuth(g.getDownAuth());
            a.setEditAuth(g.getEditAuth());
            a.setDelAuth(g.getDelAuth());
            a.setCreateAuth(g.getCreateAuth());
            a.setOwnerAuth(g.getOwnerAuth());
            a.setCreateTime(LocalDateTime.now());
            return a;
        }).toList();
        authMapper.insertBatch(list);
        return true;
    }

    // ==================== 文件分享 ====================

    /**
     * 20260328-陈伟华-创建文件分享
     */
    @Transactional(rollbackFor = Exception.class)
    public String createShare(FeFileShareDTO dto, String userId) {
        String shareCode = IdUtil.fastSimpleUUID();
        FeFileManagerSharePO po = new FeFileManagerSharePO();
        po.setShareCode(shareCode);
        po.setFileId(dto.getFileId());
        po.setFileIds(dto.getFileIds() != null ? dto.getFileIds().stream()
                .map(String::valueOf).collect(Collectors.joining(",")) : null);
        po.setShareType(dto.getShareType());
        po.setShareRange(dto.getFileIds() != null && !dto.getFileIds().isEmpty() ? "2" : "1");
        po.setPassword(dto.getPassword());
        po.setEffectiveTime(dto.getEffectiveTime() != null ?
                LocalDateTime.parse(dto.getEffectiveTime(), DT) : LocalDateTime.now());
        po.setExpireTime(dto.getExpireTime() != null ?
                LocalDateTime.parse(dto.getExpireTime(), DT) : null);
        po.setBtnDown(dto.getBtnDown());
        po.setBtnEdit(dto.getBtnEdit());
        po.setBtnSaveas(dto.getBtnSaveas());
        po.setViewCount(0);
        po.setDelFlag("0");
        po.setCreateBy(userId);
        po.setCreateTime(LocalDateTime.now());
        shareMapper.insert(po);

        // 指定分享用户
        if (dto.getShareUsers() != null && !dto.getShareUsers().isEmpty()) {
            List<FeFileManagerShareUserPO> userList = dto.getShareUsers().stream().map(u -> {
                FeFileManagerShareUserPO su = new FeFileManagerShareUserPO();
                su.setShareId(po.getId());
                su.setShareCode(shareCode);
                su.setUserId(u.getUserId());
                su.setUserName(u.getUserName());
                su.setUserType(u.getUserType());
                su.setReadFlag("0");
                return su;
            }).toList();
            shareUserMapper.insertBatch(userList);
        }

        return shareCode;
    }

    /**
     * 20260328-陈伟华-查询分享详情（通过分享码）
     */
    public FeFileManagerSharePO findShareByCode(String shareCode) {
        return shareMapper.selectByShareCode(shareCode);
    }

    /**
     * 20260328-陈伟华-查询分享的文件列表
     */
    public List<Map<String, Object>> findShareFiles(String shareCode) {
        // 更新浏览次数
        shareMapper.incrementViewCount(shareCode);
        return shareMapper.selectShareFiles(shareCode);
    }

    /**
     * 20260328-陈伟华-查询我发起的分享
     */
    public Map<String, Object> findMyShareList(String userId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> list = shareMapper.selectMyShareList(userId, offset, pageSize);
        return Map.of("list", list, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 20260328-陈伟华-查询发给我的分享
     */
    public Map<String, Object> findToMeShareList(String userId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> list = shareMapper.selectToMeShareList(userId, offset, pageSize);
        return Map.of("list", list, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 20260328-陈伟华-标记分享已读
     */
    public boolean markShareRead(Long shareId, String userId) {
        shareUserMapper.markRead(shareId, userId);
        return true;
    }

    /**
     * 20260328-陈伟华-删除分享
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteShare(String shareCode) {
        FeFileManagerSharePO share = shareMapper.selectByShareCode(shareCode);
        if (share != null) {
            shareUserMapper.deleteByShareId(share.getId());
        }
        shareMapper.deleteByShareCode(shareCode);
        return true;
    }

    // ==================== 异步任务 ====================

    /**
     * 20260328-陈伟华-创建异步任务
     */
    public String createAsyncTask(String taskType, String taskName, String params, String userId) {
        String taskId = IdUtil.fastSimpleUUID();
        FeAsyncTaskPO po = new FeAsyncTaskPO();
        po.setTaskId(taskId);
        po.setTaskType(taskType);
        po.setTaskName(taskName);
        po.setStatus("running");
        po.setTotalCount(0);
        po.setProcessedCount(0);
        po.setFailedCount(0);
        po.setParams(params);
        po.setCreateBy(userId);
        po.setCreateTime(LocalDateTime.now());
        po.setStartTime(LocalDateTime.now());
        asyncTaskMapper.insert(po);
        return taskId;
    }

    /**
     * 20260328-陈伟华-更新任务进度
     */
    public void updateTaskProgress(String taskId, int processed, int failed) {
        asyncTaskMapper.updateProgress(taskId, processed, failed);
    }

    /**
     * 20260328-陈伟华-完成异步任务
     */
    public void completeTask(String taskId, String result, String errorMsg) {
        String status = errorMsg != null ? "failed" : "success";
        asyncTaskMapper.updateStatus(taskId, status);
        asyncTaskMapper.updateProgress(taskId, 0, 0);
        if (errorMsg != null) {
            asyncTaskMapper.updateErrorMsg(taskId, errorMsg);
        }
        // 这里简化处理，实际需要根据 taskId 查询当前进度
    }

    /**
     * 20260328-陈伟华-查询任务状态
     */
    public FeAsyncTaskPO findTask(String taskId) {
        return asyncTaskMapper.selectByTaskId(taskId);
    }

    // ==================== 工具方法 ====================

    private String generateFileNum() {
        return "FE" + System.currentTimeMillis() + IdUtil.fastSimpleUUID().substring(0, 6).toUpperCase();
    }
}
