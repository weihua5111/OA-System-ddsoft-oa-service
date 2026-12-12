package org.flowengine.filemanager.domain.service.filemanager;

import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileRecord;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileShare;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileRecordRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileShareRepository;
import org.flowengine.filemanager.domain.model.filemanager.value.FileType;
import org.flowengine.filemanager.domain.model.filemanager.value.ShareStatus;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 *
 * 封装文件管理相关的领域逻辑，包括文件操作、分享、权限等
 * 协调多个聚合根和仓储之间的交互
 *
 */
public class FileManagerDomainService {

    private final FileRecordRepository fileRecordRepository;
    private final FileShareRepository fileShareRepository;
    private final FileManagerRepository fileManagerRepository;

    public FileManagerDomainService(FileRecordRepository fileRecordRepository,
                                   FileShareRepository fileShareRepository,
                                   FileManagerRepository fileManagerRepository) {
        this.fileRecordRepository = java.util.Objects.requireNonNull(fileRecordRepository, "fileRecordRepository不能为null");
        this.fileShareRepository = java.util.Objects.requireNonNull(fileShareRepository, "fileShareRepository不能为null");
        this.fileManagerRepository = java.util.Objects.requireNonNull(fileManagerRepository, "fileManagerRepository不能为null");
    }

    // ==================== 文件移动领域操作 ====================

    /**
     * 移动许可判定（含子孙环检测）。
     * 聚合内只有自身 id，看不到树的父链，环检测放在能经仓储看见整棵树的服务层：
     * 文件夹不能移动到自身，也不能移动到自己的子孙目录下（否则形成环）。
     *
     * @param fileId 待移动文件ID
     * @param targetParentId 目标父目录ID（null 表示根目录）
     * @return true 表示可以移动
     */
    public boolean canMoveTo(Long fileId, Long targetParentId) {
        if (fileId == null) {
            return false;
        }
        var fileOpt = fileManagerRepository.findById(fileId);
        if (fileOpt.isEmpty()) {
            return false;
        }
        FileLibrary file = fileOpt.get();
        if (!file.canMoveTo(targetParentId)) {
            return false;
        }
        if (!file.isFolder() || targetParentId == null) {
            return true;
        }
        List<Long> descendantIds = fileManagerRepository.selectDescendantIds(fileId);
        return descendantIds == null || !descendantIds.contains(targetParentId);
    }

    // ==================== 文件操作记录领域操作 ====================

    /**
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

        FileRecord record = FileRecord.createAccessRecord(
                fileId, fileName, fileType,
                userId, userName, ip, device, tenantCode
        );

        return fileRecordRepository.save(record);
    }

    /**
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


        FileRecord record = FileRecord.createDownloadRecord(
                fileId, fileName, fileType,
                userId, userName, ip, tenantCode
        );

        return fileRecordRepository.save(record);
    }

    /**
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


        FileRecord record = FileRecord.createEditRecord(
                fileId, fileName,
                userId, userName,
                editInfo, tenantCode
        );

        return fileRecordRepository.save(record);
    }

    /**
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


        FileRecord record = FileRecord.createDeleteRecord(
                fileId, fileName, parentId,
                userId, userName, tenantCode
        );

        return fileRecordRepository.save(record);
    }

    /**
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


        FileRecord record = FileRecord.createAuthUpdateRecord(
                fileId, fileName,
                userId, userName,
                authInfo, tenantCode
        );

        return fileRecordRepository.save(record);
    }

    /**
     *
     * @param fileId 文件ID
     * @param limit 返回数量
     * @return 操作记录列表
     */
    public List<FileRecord> getFileOperationRecords(Long fileId, int limit) {

        return fileRecordRepository.findRecentByFileId(fileId, limit);
    }

    /**
     *
     * @param userId 用户ID
     * @return 未读通知列表
     */
    public List<FileRecord> getUnreadNotifications(String userId) {

        return fileRecordRepository.findUnreadByUserId(userId);
    }

    /**
     *
     * @param userId 用户ID
     * @return 未读数量
     */
    public long countUnreadNotifications(String userId) {
        return fileRecordRepository.countUnreadByUserId(userId);
    }

    /**
     *
     * @param recordIds 记录ID列表
     * @return 更新数量
     */
    public int markNotificationsAsRead(List<Long> recordIds) {

        return fileRecordRepository.batchMarkAsRead(recordIds);
    }

    // ==================== 文件分享领域操作 ====================

    /**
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


        String shareCode = generateUniqueShareCode();

        FileShare share = FileShare.createPrivateShare(
                shareCode, fileId, password, expireDays, creator, tenantCode
        );

        return fileShareRepository.save(share);
    }

    /**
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

        String shareCode = generateUniqueShareCode();

        FileShare share = FileShare.createPublicShare(
                shareCode, fileId, shareRange, expireDays, creator, tenantCode
        );

        return fileShareRepository.save(share);
    }

    /**
     *
     * @param fileIds 文件ID列表
     * @param password 提取密码（可选）
     * @param creator 创建人
     * @param tenantCode 租户编码
     * @return 创建的分享
     */
    public FileShare createMultiFileShare(String fileIds, String password,
                                          String creator, String tenantCode) {


        String shareCode = generateUniqueShareCode();

        FileShare share = FileShare.createMultiFileShare(
                shareCode, fileIds, password, creator, tenantCode
        );

        return fileShareRepository.save(share);
    }

    /**
     *
     * @param shareCode 分享码
     * @param password 提取密码（如果需要）
     * @return 访问结果
     */
    public ShareAccessResult accessShare(String shareCode, String password) {


        var shareOpt = fileShareRepository.findByShareCode(shareCode);
        if (shareOpt.isEmpty()) {
            return ShareAccessResult.notFound();
        }

        FileShare share = shareOpt.get();

        // 已删除/未生效/已过期按各自状态报错，不再统一吞成 EXPIRED
        ShareStatus status = ShareStatus.determineStatus(
                share.getDelFlag(), share.getEffectiveTime(), share.getExpireTime());
        if (status != ShareStatus.VALID) {
            switch (status) {
                case DELETED:
                    return ShareAccessResult.deleted();
                case NOT_EFFECTIVE:
                    return ShareAccessResult.notEffective();
                default:
                    return ShareAccessResult.expired();
            }
        }

        if (share.requiresPassword()) {
            if (password == null || password.isEmpty()) {
                return ShareAccessResult.passwordRequired();
            }
            if (!share.verifyPassword(password)) {
                return ShareAccessResult.passwordError();
            }
        }

        share.incrementViewCount();
        fileShareRepository.save(share);

        return ShareAccessResult.success(share);
    }

    /**
     *
     * @param shareId 分享ID
     * @return true 表示取消成功
     */
    public boolean cancelShare(Long shareId) {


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
     *
     * @param shareId 分享ID
     * @param allowDownload 是否允许下载
     * @param allowEdit 是否允许编辑
     * @param allowSaveAs 是否允许另存为
     * @return true 表示更新成功
     */
    public boolean updateSharePermissions(Long shareId, boolean allowDownload,
                                          boolean allowEdit, boolean allowSaveAs) {

        FileShare share = fileShareRepository.findById(shareId).orElse(null);
        if (share == null) {
            return false;
        }

        String btnDown = allowDownload ? FileShare.FLAG_YES : FileShare.FLAG_NO;
        String btnEdit = allowEdit ? FileShare.FLAG_YES : FileShare.FLAG_NO;
        String btnSaveas = allowSaveAs ? FileShare.FLAG_YES : FileShare.FLAG_NO;

        // 槽位按语义命名：下载→downloadAuth、编辑→editAuth、另存为→saveAsAuth，三列各归其位
        int updated = fileShareRepository.updatePermissions(shareId, btnDown, btnEdit, btnSaveas);
        return updated > 0;
    }

    /**
     *
     * @param shareId 分享ID
     * @param days 延长天数
     * @return true 表示更新成功
     */
    public boolean extendShareExpiration(Long shareId, int days) {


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
     *
     * @param createBy 创建人
     * @param limit 返回数量
     * @return 分享列表
     */
    public List<FileShare> getUserShares(String createBy, int limit) {

        return fileShareRepository.findRecentByCreateBy(createBy, limit);
    }

    /**
     *
     * @param fileId 文件ID
     * @return 有效分享列表
     */
    public List<FileShare> getValidShares(Long fileId) {

        return fileShareRepository.findValidByFileId(fileId);
    }

    // ==================== 文件统计领域操作 ====================

    /**
     *
     * @param fileId 文件ID
     * @return 访问统计数据
     */
    public FileAccessStatistics getFileAccessStatistics(Long fileId) {


        long accessCount = fileRecordRepository.countAccessByFileId(fileId);
        long downloadCount = fileRecordRepository.countDownloadByFileId(fileId);
        long totalRecords = fileRecordRepository.countByFileId(fileId);

        return new FileAccessStatistics(fileId, accessCount, downloadCount, totalRecords);
    }

    /**
     *
     * @param userId 用户ID
     * @param days 统计天数
     * @return 用户操作统计
     */
    public UserFileStatistics getUserFileStatistics(String userId, int days) {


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
     *
     * @param fileName 文件名称
     * @return 文件类型
     */
    public FileType getFileType(String fileName) {
        return FileType.fromFileName(fileName);
    }

    /**
     *
     * @param fileName 文件名称
     * @return true 表示可预览；OTHER/未知/无扩展名一律不可预览，不抛异常
     */
    public boolean isPreviewable(String fileName) {
        FileType type = getFileType(fileName);
        String[] extensions = type.getExtensions();
        if (extensions.length == 0) {
            return false;
        }
        return FileType.isPreviewable(extensions[0]);
    }

    // ==================== 内部类：访问结果 ====================

    /**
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

        public static ShareAccessResult deleted() {
            return new ShareAccessResult(false, "DELETED", "分享已删除", null);
        }

        public static ShareAccessResult notEffective() {
            return new ShareAccessResult(false, "NOT_EFFECTIVE", "分享未生效", null);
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
