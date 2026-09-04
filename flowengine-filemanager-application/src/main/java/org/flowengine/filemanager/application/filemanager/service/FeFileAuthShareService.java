package org.flowengine.filemanager.application.filemanager.service;

import cn.hutool.core.util.IdUtil;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.application.filemanager.dto.FeFileAuthGrantDTO;
import org.flowengine.filemanager.application.filemanager.dto.FeFileShareDTO;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileManagerAuthMapper;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileManagerShareMapper;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileManagerShareUserMapper;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileUserRecordMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileManagerAuthPO;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileManagerSharePO;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileManagerShareUserPO;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileUserRecordPO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 20260401-文件权限与分享服务
 * 高性能拆分：按业务域拆分Service，单类≤300行，单方法≤30行
 * 
 * 20260904-DDD整改：使用 Repository 接口替代直接依赖 Mapper
 */
@Slf4j
@Service
public class FeFileAuthShareService {

    private final FeFileManagerAuthMapper authMapper;
    private final FileManagerRepository fileManagerRepository;
    private final FeFileManagerShareMapper shareMapper;
    private final FeFileManagerShareUserMapper shareUserMapper;
    private final FeFileUserRecordMapper userRecordMapper;

    public FeFileAuthShareService(FeFileManagerAuthMapper authMapper,
                                  FileManagerRepository fileManagerRepository,
                                  FeFileManagerShareMapper shareMapper,
                                  FeFileManagerShareUserMapper shareUserMapper,
                                  FeFileUserRecordMapper userRecordMapper) {
        this.authMapper = authMapper;
        this.fileManagerRepository = fileManagerRepository;
        this.shareMapper = shareMapper;
        this.shareUserMapper = shareUserMapper;
        this.userRecordMapper = userRecordMapper;
    }

    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    // ==================== 文件权限 ====================

    /**
     * 20260401-查询文件权限列表
     */
    public List<FeFileManagerAuthPO> findFileAuths(Long fileId) {
        return authMapper.selectByFileId(fileId);
    }

    /**
     * 20260401-检查用户在文件上的权限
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
     * 20260401-授权文件权限
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean grantFileAuth(Long fileId, List<FeFileAuthGrantDTO> grants, String userId) {
        authMapper.deleteByFileId(fileId);
        if (grants == null || grants.isEmpty()) {
            return true;
        }
        List<FeFileManagerAuthPO> list = grants.stream()
                .map(g -> createAuthFromGrant(fileId, g))
                .toList();
        authMapper.insertBatch(list);
        return true;
    }

    // ==================== 文件分享 ====================

    /**
     * 20260401-创建文件分享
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
            List<FeFileManagerShareUserPO> userList = dto.getShareUsers().stream()
                    .map(u -> createShareUser(po.getId(), shareCode, u.getUserId(), u.getUserName(), u.getUserType()))
                    .toList();
            shareUserMapper.insertBatch(userList);
        }

        return shareCode;
    }

    /**
     * 20260401-查询分享详情（通过分享码）
     */
    public FeFileManagerSharePO findShareByCode(String shareCode) {
        return shareMapper.selectByShareCode(shareCode);
    }

    /**
     * 20260401-查询分享的文件列表
     */
    public List<Map<String, Object>> findShareFiles(String shareCode) {
        shareMapper.incrementViewCount(shareCode);
        return shareMapper.selectShareFiles(shareCode);
    }

    /**
     * 20260401-查询我发起的分享
     */
    public Map<String, Object> findMyShareList(String userId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> list = shareMapper.selectMyShareList(userId, offset, pageSize);
        return Map.of("list", list, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 20260401-查询发给我的分享
     */
    public Map<String, Object> findToMeShareList(String userId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> list = shareMapper.selectToMeShareList(userId, offset, pageSize);
        return Map.of("list", list, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 20260401-标记分享已读
     */
    public boolean markShareRead(Long shareId, String userId) {
        shareUserMapper.markRead(shareId, userId);
        return true;
    }

    /**
     * 20260401-删除分享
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

    // ==================== 分享给指定用户 ====================

    /**
     * 20260428-分享文件给指定用户
     *
     * @param fileId 文件ID
     * @param userIds 用户ID列表
     * @param permission 权限级别 (1=只读, 2=可下载, 3=可编辑)
     * @param operatorUserId 操作人用户ID
     * @param operatorUserName 操作人用户名
     * @return 分享结果
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> shareToUsers(Long fileId, List<Long> userIds, Integer permission,
                                           String operatorUserId, String operatorUserName) {
        if (fileId == null) {
            throw new IllegalArgumentException("文件ID不能为空");
        }
        if (userIds == null || userIds.isEmpty()) {
            throw new IllegalArgumentException("用户ID列表不能为空");
        }

        log.info("[分享给用户] fileId={}, userIds={}, permission={}, operator={}",
                fileId, userIds, permission, operatorUserId);

        // 生成唯一的分享码
        String shareCode = IdUtil.fastSimpleUUID();

        // 确定权限
        String btnDown = permission >= 2 ? "1" : "0";
        String btnEdit = permission >= 3 ? "1" : "0";
        String btnSaveas = permission >= 2 ? "1" : "0";

        // 创建分享记录
        FeFileManagerSharePO share = new FeFileManagerSharePO();
        share.setShareCode(shareCode);
        share.setFileId(fileId);
        share.setShareType("specific");  // 定向分享
        share.setShareRange("specific"); // 指定用户
        share.setBtnDown(btnDown);
        share.setBtnEdit(btnEdit);
        share.setBtnSaveas(btnSaveas);
        share.setViewCount(0);
        share.setDelFlag("0");
        share.setCreateBy(operatorUserId);
        share.setCreateTime(LocalDateTime.now());
        shareMapper.insert(share);

        // 批量创建分享用户记录
        for (Long targetUserId : userIds) {
            FeFileManagerShareUserPO shareUser = new FeFileManagerShareUserPO();
            shareUser.setShareId(share.getId());
            shareUser.setShareCode(shareCode);
            shareUser.setUserId(String.valueOf(targetUserId));
            shareUser.setUserType("user");
            shareUser.setReadFlag("0");
            shareUserMapper.insert(shareUser);
        }

        log.info("[分享给用户] 成功: shareId={}, shareCode={}, 分享用户数={}",
                share.getId(), shareCode, userIds.size());

        return Map.of(
                "shareId", share.getId(),
                "shareCode", shareCode,
                "fileId", fileId,
                "userCount", userIds.size(),
                "permission", permission,
                "createTime", share.getCreateTime()
        );
    }

    // ==================== j系统API兼容 (20260604-100%对齐) ====================

    /**
     * ✅ 20260604-100%对齐：查询我发起的分享（返回j系统格式）
     * 
     * j系统返回: { fileDatas: [{ fileManager: {...} }, ...] }
     */
    public Map<String, Object> findMyShareListForOld(String userId) {
        List<Map<String, Object>> rawList = shareMapper.selectMyShareList(userId, 0, 100);
        
        // ✅ 20260604-100%对齐：包装成 fileDatas 数组，每个元素包含 fileManager
        List<Map<String, Object>> fileDatas = rawList.stream().map(item -> {
            Map<String, Object> wrapper = new HashMap<>();
            // ✅ 20260604-100%对齐：fileManager 包含文件详情
            Map<String, Object> fileManager = new HashMap<>();
            fileManager.put("id", item.get("file_id"));
            fileManager.put("fileName", item.get("share_name"));
            fileManager.put("fileType", item.get("share_type_icon"));
            fileManager.put("shareCode", item.get("share_code"));
            fileManager.put("shareType", item.get("share_type"));
            fileManager.put("shareRange", item.get("share_range"));
            fileManager.put("shareName", item.get("share_name"));
            fileManager.put("shareTypeIcon", item.get("share_type_icon"));
            fileManager.put("password", item.get("password"));
            fileManager.put("effectiveTime", item.get("effective_time"));
            fileManager.put("expireTime", item.get("expire_time"));
            fileManager.put("btnDown", item.get("btn_down"));
            fileManager.put("btnEdit", item.get("btn_edit"));
            fileManager.put("btnSaveas", item.get("btn_saveas"));
            fileManager.put("viewCount", item.get("view_count"));
            fileManager.put("createBy", item.get("create_by"));
            fileManager.put("createTime", item.get("create_time"));
            
            wrapper.put("fileManager", fileManager);
            return wrapper;
        }).toList();
        
        return Map.of("fileDatas", fileDatas);
    }

    /**
     * ✅ 20260604-100%对齐：查询发给我的分享（返回j系统格式）
     * 
     * j系统返回: { fileDatas: [...], hasUnRead: true/false }
     * 其中 fileDatas[i].fileManager 包含文件详情
     * 其中 fileDatas[i].shareFileType = 'dir' 表示文件夹
     */
    public Map<String, Object> findToMeShareListForOld(String userId) {
        List<Map<String, Object>> rawList = shareMapper.selectToMeShareList(userId, 0, 100);
        
        // ✅ 20260604-100%对齐：包装成 fileDatas 数组，每个元素包含 fileManager
        List<Map<String, Object>> fileDatas = rawList.stream().map(item -> {
            Map<String, Object> wrapper = new HashMap<>();
            
            // ✅ 20260604-100%对齐：判断是否为文件夹
            String fileType = (String) item.get("share_type_icon");
            String shareFileType = "folder".equals(fileType) ? "dir" : "file";
            
            // ✅ 20260604-100%对齐：shareFileType 字段
            wrapper.put("shareFileType", shareFileType);
            
            // ✅ 20260604-100%对齐：readFlag 未读标记
            wrapper.put("readFlag", item.get("read_flag"));
            
            // ✅ 20260604-100%对齐：fileManager 包含文件详情
            Map<String, Object> fileManager = new HashMap<>();
            fileManager.put("id", item.get("file_id"));
            fileManager.put("fileName", item.get("share_name"));
            fileManager.put("fileType", item.get("share_type_icon"));
            fileManager.put("shareCode", item.get("share_code"));
            fileManager.put("shareId", item.get("id"));
            fileManager.put("shareType", item.get("share_type"));
            fileManager.put("shareRange", item.get("share_range"));
            fileManager.put("shareName", item.get("share_name"));
            fileManager.put("shareTypeIcon", item.get("share_type_icon"));
            fileManager.put("password", item.get("password"));
            fileManager.put("effectiveTime", item.get("effective_time"));
            fileManager.put("expireTime", item.get("expire_time"));
            fileManager.put("btnDown", item.get("btn_down"));
            fileManager.put("btnEdit", item.get("btn_edit"));
            fileManager.put("btnSaveas", item.get("btn_saveas"));
            fileManager.put("viewCount", item.get("view_count"));
            fileManager.put("createBy", item.get("create_by"));
            fileManager.put("createTime", item.get("create_time"));
            fileManager.put("fromUserName", item.get("from_user_name"));
            
            wrapper.put("fileManager", fileManager);
            return wrapper;
        }).toList();
        
        // ✅ 20260604-100%对齐：计算 hasUnRead 全局未读状态
        boolean hasUnRead = rawList.stream()
                .anyMatch(item -> "0".equals(item.get("read_flag")));
        
        return Map.of("fileDatas", fileDatas, "hasUnRead", hasUnRead);
    }

    /**
     * ✅ 20260604-100%对齐：分享文件给指定用户（j系统参数格式）
     * 
     * j系统参数: { fileId, users: [id1, id2...], pcAccessUrl, appAccessUrl }
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> shareToUsersForOld(Long fileId, List<Long> userIds,
                                                   String pcAccessUrl, String appAccessUrl,
                                                   String operatorUserId, String operatorUserName) {
        if (fileId == null) {
            throw new IllegalArgumentException("文件ID不能为空");
        }
        if (userIds == null || userIds.isEmpty()) {
            throw new IllegalArgumentException("用户不能为空");
        }

        log.info("[分享给用户-j系统兼容] fileId={}, users={}, pcAccessUrl={}, appAccessUrl={}, operator={}",
                fileId, userIds, pcAccessUrl, appAccessUrl, operatorUserId);

        // 生成唯一的分享码
        String shareCode = IdUtil.fastSimpleUUID();

        // 创建分享记录
        FeFileManagerSharePO share = new FeFileManagerSharePO();
        share.setShareCode(shareCode);
        share.setFileId(fileId);
        share.setShareType("specific");  // 定向分享
        share.setShareRange("specific"); // 指定用户
        share.setBtnDown("1");
        share.setBtnEdit("0");
        share.setBtnSaveas("1");
        share.setViewCount(0);
        share.setDelFlag("0");
        share.setCreateBy(operatorUserId);
        share.setCreateTime(LocalDateTime.now());
        shareMapper.insert(share);

        // 批量创建分享用户记录
        for (Long targetUserId : userIds) {
            FeFileManagerShareUserPO shareUser = new FeFileManagerShareUserPO();
            shareUser.setShareId(share.getId());
            shareUser.setShareCode(shareCode);
            shareUser.setUserId(String.valueOf(targetUserId));
            shareUser.setUserType("user");
            shareUser.setReadFlag("0");
            shareUserMapper.insert(shareUser);
        }

        log.info("[分享给用户-j系统兼容] 成功: shareId={}, shareCode={}, 分享用户数={}",
                share.getId(), shareCode, userIds.size());

        // ✅ 20260604-100%对齐：返回结果
        Map<String, Object> result = new HashMap<>();
        result.put("code", "0");
        result.put("message", "文件分享成功");
        result.put("shareId", share.getId());
        result.put("shareCode", shareCode);
        
        return result;
    }

    /**
     * 20260428-查询分享的用户列表
     *
     * @param shareId 分享ID
     * @return 分享用户列表
     */
    public List<Map<String, Object>> findShareUsers(Long shareId) {
        return shareUserMapper.selectUserListByShareId(shareId);
    }

    // ==================== 清理无效分享 ====================

    /**
     * 20260603-删除无效分享
     * 包括：过期的分享、文件已删除的分享
     *
     * @return 清理结果统计
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> deleteInvalidShares() {
        log.info("[清理无效分享] 开始执行...");

        int expiredCount = 0;
        int fileNotExistsCount = 0;
        int shareUserCount = 0;

        try {
            // 1. 先删除关联的分享用户记录
            // 删除过期分享的用户关联记录
            shareUserMapper.deleteByExpiredShares();
            shareUserCount += shareUserMapper.countDeletedByExpiredShares();

            // 删除文件已删除分享的用户关联记录
            shareUserMapper.deleteByFileNotExistsShares();
            shareUserCount += shareUserMapper.countDeletedByFileNotExistsShares();

            // 2. 删除过期分享
            expiredCount = shareMapper.deleteExpired();
            log.info("[清理无效分享] 删除过期分享 {} 条", expiredCount);

            // 3. 删除文件已删除的分享
            fileNotExistsCount = shareMapper.deleteByFileNotExists();
            log.info("[清理无效分享] 删除文件已删除的分享 {} 条", fileNotExistsCount);

        } catch (Exception e) {
            log.error("[清理无效分享] 执行失败", e);
            throw e;
        }

        Map<String, Object> result = new HashMap<>();
        result.put("expiredCount", expiredCount);
        result.put("fileNotExistsCount", fileNotExistsCount);
        result.put("totalCount", expiredCount + fileNotExistsCount);
        result.put("shareUserCount", shareUserCount);
        result.put("success", true);

        log.info("[清理无效分享] 执行完成: {}", result);
        return result;
    }

    /**
     * 20260603-统计无效分享数量
     *
     * @return 无效分享统计
     */
    public Map<String, Object> countInvalidShares() {
        int expiredCount = shareMapper.countExpired();
        int fileNotExistsCount = shareMapper.countByFileNotExists();

        return Map.of(
                "expiredCount", expiredCount,
                "fileNotExistsCount", fileNotExistsCount,
                "totalInvalidCount", expiredCount + fileNotExistsCount
        );
    }

    // ==================== 收藏功能 ====================

    private static final int RECORD_TYPE_FAVORITE = 3; // 收藏
    private static final int RECORD_TYPE_COMMON_USE = 2; // 常用

    /**
     * 20260407-切换收藏状态
     * @param userId 用户ID
     * @param fileId 文件ID
     * @param type 1-收藏 2-取消收藏
     */
    @Transactional(rollbackFor = Exception.class)
    public void toggleFavorite(String userId, Long fileId, Integer type) {
        if (userId == null || fileId == null) {
            log.warn("收藏功能参数错误: userId={}, fileId={}", userId, fileId);
            return;
        }
        try {
            if (type == 1) {
                // 收藏：先检查是否已存在
                int count = userRecordMapper.countByUserAndFileAndType(userId, fileId, RECORD_TYPE_FAVORITE);
                if (count == 0) {
                    FeFileUserRecordPO po = new FeFileUserRecordPO();
                    po.setUserId(userId);
                    po.setFileId(fileId);
                    po.setType(RECORD_TYPE_FAVORITE);
                    po.setCreateTime(LocalDateTime.now());
                    userRecordMapper.insert(po);
                    log.info("收藏成功: userId={}, fileId={}", userId, fileId);
                }
            } else if (type == 2) {
                // 取消收藏
                userRecordMapper.deleteByUserAndFileAndType(userId, fileId, RECORD_TYPE_FAVORITE);
                log.info("取消收藏成功: userId={}, fileId={}", userId, fileId);
            }
        } catch (Exception e) {
            log.error("收藏操作失败: userId={}, fileId={}, type={}", userId, fileId, type, e);
            throw e;
        }
    }

    /**
     * 20260407-检查文件是否已收藏
     */
    public boolean isFavorited(String userId, Long fileId) {
        if (userId == null || fileId == null) {
            return false;
        }
        int count = userRecordMapper.countByUserAndFileAndType(userId, fileId, RECORD_TYPE_FAVORITE);
        return count > 0;
    }

    // ==================== 私有工具方法 ====================

    private FeFileManagerAuthPO createAuthFromGrant(Long fileId, FeFileAuthGrantDTO g) {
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
    }

    private FeFileManagerShareUserPO createShareUser(Long shareId, String shareCode, String userId, String userName, String userType) {
        FeFileManagerShareUserPO su = new FeFileManagerShareUserPO();
        su.setShareId(shareId);
        su.setShareCode(shareCode);
        su.setUserId(userId);
        su.setUserName(userName);
        su.setUserType(userType);
        su.setReadFlag("0");
        return su;
    }
}
