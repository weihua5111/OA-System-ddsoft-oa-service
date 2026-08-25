package org.flowengine.filemanager.domain.service.filemanager;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileRecord;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileShare;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileRecordRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileShareRepository;
import org.flowengine.filemanager.domain.model.filemanager.value.FileType;
import org.flowengine.filemanager.domain.model.filemanager.value.ShareStatus;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 20260402-文件管理领域服务
 *
 * 封装文件管理相关的领域逻辑，包括文件操作、分享、权限等
 * 协调多个聚合根和仓储之间的交互
 *
 * @author 陈伟华
 */
@Slf4j
public class FileManagerDomainService {

    private final FileRecordRepository fileRecordRepository;
    private final FileShareRepository fileShareRepository;

    public FileManagerDomainService(FileRecordRepository fileRecordRepository,
                                   FileShareRepository fileShareRepository) {
        this.fileRecordRepository = java.util.Objects.requireNonNull(fileRecordRepository, "fileRecordRepository不能为null");
        this.fileShareRepository = java.util.Objects.requireNonNull(fileShareRepository, "fileShareRepository不能为null");
    }

    // ==================== 文件操作记录领域操作 ====================

    /**
     * 20260402-记录文件访问
     *
     * @param fileId 文件ID
     * @param fileName 文件名称
     * @param fileType 文件类型
     * @param userId 操作人ID
     * @param userName 操作人姓名
     * @param ip IP地址
     * @param device 设备类型
     * @param tenantCode 租户编码
     * @return 创建的记录
     */
    public FileRecord recordFileAccess(Long fileId, String fileName, String fileType,
                                       String userId, String userName, String ip,
                                       String device, String tenantCode) {
        log.info("记录文件访问: fileId={}, fileName={}, userId={}", fileId, fileName, userId);

        FileRecord record = FileRecord.createAccessRecord(
                fileId, fileName, fileType,
                userId, userName, ip, device, tenantCode
        );

        return fileRecordRepository.save(record);
    }

    /**
     * 20260402-记录文件下载
     *
     * @param fileId 文件ID
     * @param fileName 文件名称
     * @param fileType 文件类型
     * @param userId 操作人ID
     * @param userName 操作人姓名
     * @param ip IP地址
     * @param tenantCode 租户编码
     * @return 创建的记录
     */
    public FileRecord recordFileDownload(Long fileId, String fileName, String fileType,
                                         String userId, String userName, String ip,
                                         String tenantCode) {
        log.info("记录文件下载: fileId={}, fileName={}, userId={}", fileId, fileName, userId);

        FileRecord record = FileRecord.createDownloadRecord(
                fileId, fileName, fileType,
                userId, userName, ip, tenantCode
        );

        return fileRecordRepository.save(record);
    }

    /**
     * 20260402-记录文件编辑
     *
     * @param fileId 文件ID
     * @param fileName 文件名称
     * @param userId 操作人ID
     * @param userName 操作人姓名
     * @param editInfo 编辑信息
     * @param tenantCode 租户编码
     * @return 创建的记录
     */
    public FileRecord recordFileEdit(Long fileId, String fileName,
                                     String userId, String userName,
                                     String editInfo, String tenantCode) {
        log.info("记录文件编辑: fileId={}, fileName={}, userId={}", fileId, fileName, userId);

        FileRecord record = FileRecord.createEditRecord(
                fileId, fileName,
                userId, userName,
                editInfo, tenantCode
        );

        return fileRecordRepository.save(record);
    }

    /**
     * 20260402-记录文件删除
     *
     * @param fileId 文件ID
     * @param fileName 文件名称
     * @param parentId 父文件ID
     * @param userId 操作人ID
     * @param userName 操作人姓名
     * @param tenantCode 租户编码
     * @return 创建的记录
     */
    public FileRecord recordFileDelete(Long fileId, String fileName, Long parentId,
                                       String userId, String userName, String tenantCode) {
        log.info("记录文件删除: fileId={}, fileName={}, userId={}", fileId, fileName, userId);

        FileRecord record = FileRecord.createDeleteRecord(
                fileId, fileName, parentId,
                userId, userName, tenantCode
        );

        return fileRecordRepository.save(record);
    }

    /**
     * 20260402-记录权限更新
     *
     * @param fileId 文件ID
     * @param fileName 文件名称
     * @param userId 操作人ID
     * @param userName 操作人姓名
     * @param authInfo 权限更新信息
     * @param tenantCode 租户编码
     * @return 创建的记录
     */
    public FileRecord recordAuthUpdate(Long fileId, String fileName,
                                       String userId, String userName,
                                       String authInfo, String tenantCode) {
        log.info("记录权限更新: fileId={}, fileName={}, userId={}", fileId, fileName, userId);

        FileRecord record = FileRecord.createAuthUpdateRecord(
                fileId, fileName,
                userId, userName,
                authInfo, tenantCode
        );

        return fileRecordRepository.save(record);
    }

    /**
     * 20260402-获取文件的操作记录
     *
     * @param fileId 文件ID
     * @param limit 返回数量
     * @return 操作记录列表
     */
    public List<FileRecord> getFileOperationRecords(Long fileId, int limit) {
        log.info("获取文件操作记录: fileId={}, limit={}", fileId, limit);
        return fileRecordRepository.findRecentByFileId(fileId, limit);
    }

    /**
     * 20260402-获取用户的未读通知
     *
     * @param userId 用户ID
     * @return 未读通知列表
     */
    public List<FileRecord> getUnreadNotifications(String userId) {
        log.info("获取用户未读通知: userId={}", userId);
        return fileRecordRepository.findUnreadByUserId(userId);
    }

    /**
     * 20260402-统计用户未读通知数量
     *
     * @param userId 用户ID
     * @return 未读数量
     */
    public long countUnreadNotifications(String userId) {
        return fileRecordRepository.countUnreadByUserId(userId);
    }

    /**
     * 20260402-批量标记通知为已读
     *
     * @param recordIds 记录ID列表
     * @return 更新数量
     */
    public int markNotificationsAsRead(List<Long> recordIds) {
        log.info("批量标记通知为已读: count={}", recordIds.size());
        return fileRecordRepository.batchMarkAsRead(recordIds);
    }

    // ==================== 文件分享领域操作 ====================

    /**
     * 20260402-创建私密分享
     *
     * @param fileId 文件ID
     * @param password 提取密码（可选）
     * @param expireDays 过期天数（0表示永不过期）
     * @param creator 创建人
     * @param tenantCode 租户编码
     * @return 创建的分享
     */
    public FileShare createPrivateShare(Long fileId, String password, int expireDays,
                                        String creator, String tenantCode) {
        log.info("创建私密分享: fileId={}, expireDays={}, creator={}", fileId, expireDays, creator);

        String shareCode = generateUniqueShareCode();

        FileShare share = FileShare.createPrivateShare(
                shareCode, fileId, password, expireDays, creator, tenantCode
        );

        return fileShareRepository.save(share);
    }

    /**
     * 20260402-创建公共分享
     *
     * @param fileId 文件ID
     * @param shareRange 分享范围
     * @param expireDays 过期天数
     * @param creator 创建人
     * @param tenantCode 租户编码
     * @return 创建的分享
     */
    public FileShare createPublicShare(Long fileId, String shareRange, int expireDays,
                                       String creator, String tenantCode) {
        log.info("创建公共分享: fileId={}, shareRange={}, expireDays={}, creator={}",
                fileId, shareRange, expireDays, creator);

        String shareCode = generateUniqueShareCode();

        FileShare share = FileShare.createPublicShare(
                shareCode, fileId, shareRange, expireDays, creator, tenantCode
        );

        return fileShareRepository.save(share);
    }

    /**
     * 20260402-创建多文件分享
     *
     * @param fileIds 文件ID列表
     * @param password 提取密码（可选）
     * @param creator 创建人
     * @param tenantCode 租户编码
     * @return 创建的分享
     */
    public FileShare createMultiFileShare(String fileIds, String password,
                                          String creator, String tenantCode) {
        log.info("创建多文件分享: fileIds={}, creator={}", fileIds, creator);

        String shareCode = generateUniqueShareCode();

        FileShare share = FileShare.createMultiFileShare(
                shareCode, fileIds, password, creator, tenantCode
        );

        return fileShareRepository.save(share);
    }

    /**
     * 20260402-访问分享链接
     *
     * @param shareCode 分享码
     * @param password 提取密码（如果需要）
     * @return 访问结果
     */
    public ShareAccessResult accessShare(String shareCode, String password) {
        log.info("访问分享链接: shareCode={}", shareCode);

        var shareOpt = fileShareRepository.findByShareCode(shareCode);
        if (shareOpt.isEmpty()) {
            return ShareAccessResult.notFound();
        }

        FileShare share = shareOpt.get();

        if (share.isExpired() || !share.isValid()) {
            return ShareAccessResult.expired();
        }

        if (share.requiresPassword()) {
            if (!share.verifyPassword(password)) {
                return ShareAccessResult.passwordRequired();
            }
        }

        share.incrementViewCount();
        fileShareRepository.save(share);

        return ShareAccessResult.success(share);
    }

    /**
     * 20260402-取消分享
     *
     * @param shareId 分享ID
     * @return true 表示取消成功
     */
    public boolean cancelShare(Long shareId) {
        log.info("取消分享: shareId={}", shareId);

        var shareOpt = fileShareRepository.findById(shareId);
        if (shareOpt.isEmpty()) {
            return false;
        }

        FileShare share = shareOpt.get();
        share.markDeleted();
        fileShareRepository.save(share);

        return true;
    }

    /**
     * 20260402-更新分享权限
     *
     * @param shareId 分享ID
     * @param allowDownload 是否允许下载
     * @param allowEdit 是否允许编辑
     * @param allowSaveAs 是否允许另存为
     * @return true 表示更新成功
     */
    public boolean updateSharePermissions(Long shareId, boolean allowDownload,
                                          boolean allowEdit, boolean allowSaveAs) {
        log.info("更新分享权限: shareId={}, allowDownload={}, allowEdit={}, allowSaveAs={}",
                shareId, allowDownload, allowEdit, allowSaveAs);

        String btnDown = allowDownload ? FileShare.FLAG_YES : FileShare.FLAG_NO;
        String btnEdit = allowEdit ? FileShare.FLAG_YES : FileShare.FLAG_NO;
        String btnSaveas = allowSaveAs ? FileShare.FLAG_YES : FileShare.FLAG_NO;

        return fileShareRepository.updatePermissions(shareId, btnDown, btnEdit, btnSaveas);
    }

    /**
     * 20260402-延长分享有效期
     *
     * @param shareId 分享ID
     * @param days 延长天数
     * @return true 表示更新成功
     */
    public boolean extendShareExpiration(Long shareId, int days) {
        log.info("延长分享有效期: shareId={}, days={}", shareId, days);

        var shareOpt = fileShareRepository.findById(shareId);
        if (shareOpt.isEmpty()) {
            return false;
        }

        FileShare share = shareOpt.get();
        share.extendExpiration(days);
        fileShareRepository.save(share);

        return true;
    }

    /**
     * 20260402-获取用户的分享列表
     *
     * @param createBy 创建人
     * @param limit 返回数量
     * @return 分享列表
     */
    public List<FileShare> getUserShares(String createBy, int limit) {
        log.info("获取用户分享列表: createBy={}, limit={}", createBy, limit);
        return fileShareRepository.findRecentByCreateBy(createBy, limit);
    }

    /**
     * 20260402-获取文件的所有有效分享
     *
     * @param fileId 文件ID
     * @return 有效分享列表
     */
    public List<FileShare> getValidShares(Long fileId) {
        log.info("获取文件有效分享: fileId={}", fileId);
        return fileShareRepository.findValidByFileId(fileId);
    }

    // ==================== 文件统计领域操作 ====================

    /**
     * 20260402-获取文件访问统计
     *
     * @param fileId 文件ID
     * @return 访问统计数据
     */
    public FileAccessStatistics getFileAccessStatistics(Long fileId) {
        log.info("获取文件访问统计: fileId={}", fileId);

        long accessCount = fileRecordRepository.countAccessByFileId(fileId);
        long downloadCount = fileRecordRepository.countDownloadByFileId(fileId);
        long totalRecords = fileRecordRepository.countByFileId(fileId);

        return new FileAccessStatistics(fileId, accessCount, downloadCount, totalRecords);
    }

    /**
     * 20260402-获取用户的文件操作统计
     *
     * @param userId 用户ID
     * @param days 统计天数
     * @return 用户操作统计
     */
    public UserFileStatistics getUserFileStatistics(String userId, int days) {
        log.info("获取用户文件操作统计: userId={}, days={}", userId, days);

        List<FileRecord> recentRecords = fileRecordRepository.findRecentDays(userId, days);

        long downloadCount = recentRecords.stream()
                .filter(r -> FileRecord.RECORD_TYPE_DOWNLOAD.equals(r.getRecordType()))
                .count();

        long editCount = recentRecords.stream()
                .filter(r -> FileRecord.RECORD_TYPE_EDIT.equals(r.getRecordType()))
                .count();

        return new UserFileStatistics(userId, days, recentRecords.size(), downloadCount, editCount);
    }

    // ==================== 辅助方法 ====================

    /**
     * 20260402-生成唯一的分享码
     *
     * @return 唯一的分享码
     */
    private String generateUniqueShareCode() {
        String shareCode;
        do {
            shareCode = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        } while (fileShareRepository.existsByShareCode(shareCode));
        return shareCode;
    }

    /**
     * 20260402-获取文件类型信息
     *
     * @param fileName 文件名称
     * @return 文件类型
     */
    public FileType getFileType(String fileName) {
        return FileType.fromFileName(fileName);
    }

    /**
     * 20260402-判断文件是否可预览
     *
     * @param fileName 文件名称
     * @return true 表示可预览
     */
    public boolean isPreviewable(String fileName) {
        FileType type = getFileType(fileName);
        return FileType.isPreviewable(type.getExtensions()[0]);
    }

    // ==================== 内部类：访问结果 ====================

    /**
     * 20260402-分享访问结果
     */
    public static class ShareAccessResult {
        private final boolean success;
        private final String errorCode;
        private final String errorMessage;
        private final FileShare share;

        private ShareAccessResult(boolean success, String errorCode, String errorMessage, FileShare share) {
            this.success = success;
            this.errorCode = errorCode;
            this.errorMessage = errorMessage;
            this.share = share;
        }

        public static ShareAccessResult success(FileShare share) {
            return new ShareAccessResult(true, null, null, share);
        }

        public static ShareAccessResult notFound() {
            return new ShareAccessResult(false, "NOT_FOUND", "分享不存在或已删除", null);
        }

        public static ShareAccessResult expired() {
            return new ShareAccessResult(false, "EXPIRED", "分享已过期", null);
        }

        public static ShareAccessResult passwordRequired() {
            return new ShareAccessResult(false, "PASSWORD_REQUIRED", "请输入提取密码", null);
        }

        public static ShareAccessResult passwordError() {
            return new ShareAccessResult(false, "PASSWORD_ERROR", "提取密码错误", null);
        }

        public boolean isSuccess() {
            return success;
        }

        public String getErrorCode() {
            return errorCode;
        }

        public String getErrorMessage() {
            return errorMessage;
        }

        public FileShare getShare() {
            return share;
        }
    }

    // ==================== 内部类：访问统计 ====================

    /**
     * 20260402-文件访问统计数据
     */
    public static class FileAccessStatistics {
        private final Long fileId;
        private final long accessCount;
        private final long downloadCount;
        private final long totalRecords;

        public FileAccessStatistics(Long fileId, long accessCount, long downloadCount, long totalRecords) {
            this.fileId = fileId;
            this.accessCount = accessCount;
            this.downloadCount = downloadCount;
            this.totalRecords = totalRecords;
        }

        public Long getFileId() {
            return fileId;
        }

        public long getAccessCount() {
            return accessCount;
        }

        public long getDownloadCount() {
            return downloadCount;
        }

        public long getTotalRecords() {
            return totalRecords;
        }
    }

    // ==================== 内部类：用户统计 ====================

    /**
     * 20260402-用户文件操作统计数据
     */
    public static class UserFileStatistics {
        private final String userId;
        private final int days;
        private final long totalOperations;
        private final long downloadCount;
        private final long editCount;

        public UserFileStatistics(String userId, int days, long totalOperations,
                                  long downloadCount, long editCount) {
            this.userId = userId;
            this.days = days;
            this.totalOperations = totalOperations;
            this.downloadCount = downloadCount;
            this.editCount = editCount;
        }

        public String getUserId() {
            return userId;
        }

        public int getDays() {
            return days;
        }

        public long getTotalOperations() {
            return totalOperations;
        }

        public long getDownloadCount() {
            return downloadCount;
        }

        public long getEditCount() {
            return editCount;
        }
    }
}
