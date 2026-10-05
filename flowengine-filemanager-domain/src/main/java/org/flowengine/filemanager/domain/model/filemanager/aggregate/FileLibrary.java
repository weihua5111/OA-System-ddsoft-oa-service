package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import java.time.LocalDateTime;

/**
 * 20260402-文件库聚合根
 * 对应表: fe_file_manager
 *
 * 文件管理实体，代表云盘中的一个文件或文件夹
 *
 * @author 陈伟华
 */
public class FileLibrary {

    /** 文件ID */
    private Long id;

    /** 文件名称 */
    private String fileName;

    /** 文件大小（字节） */
    private Long fileSize;

    /** 文件类型 */
    private String fileType;

    /** 文件后缀 */
    private String fileSuffix;

    /** 文件 MD5（秒传 / 去重） */
    private String fileMd5;

    /** 文件访问URL */
    private String fileHref;

    /** 文件存储路径 */
    private String filePath;

    /** 父文件ID */
    private Long fileParentId;

    /** 文件层级 */
    private Integer fileFloor;

    /** 父文件路径 */
    private String fileParentPath;

    /** 原始文件URL */
    private String fileOrigUrl;

    /** 版本号 */
    private Integer versionNum;

    /** 删除标志: 0-正常, 1-已删除 */
    private String delFlag;

    /** 回收站标志: 0-不在回收站, 1-在回收站 */
    private String recycleFlag;

    /** 文件编号 */
    private String fileNum;

    /** 库标志 */
    private String libraryFlag;

    /** 库ID */
    private Long libraryId;

    /** 库类型 */
    private String libraryType;

    /** 是否公开: 0-私有, 1-公开 */
    private String isPublic;

    /** 文件描述 */
    private String description;

    /** 标签（JSON格式） */
    private String tags;

    /** 排序顺序 */
    private Integer sortOrder;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 租户编码 */
    private String tenantCode;

    /** 备注 */
    private String remark;

    /** 封面 */
    private String cover;

    /** 标题 */
    private String title;

    /** 字号 */
    private Integer fontSize;

    /** 标题背景 */
    private String titleBackground;

    /** 背景色 */
    private String backgroundColor;

    /** 背景图片 */
    private String backgroundImageUrl;

    /** 布局 */
    private String layout;

    /** Tab数量 */
    private Integer tabNum;

    /** 分类 */
    private String libraryCategory;

    /** 图标 */
    private String icon;

    /** 颜色 */
    private String color;

    /** 状态 */
    private String status;

    /** 物理文件是否存在: 1-存在, 0-不存在, null-未检查 */
    private Integer fileExists;

    /** 文件存在状态检查时间 */
    private LocalDateTime fileExistsCheckTime;

    // ==================== Lombok @Data / @Builder 手动生成 ====================

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }

    public Long getFileSize() { return fileSize; }
    public void setFileSize(Long fileSize) { this.fileSize = fileSize; }

    public String getFileType() { return fileType; }
    public void setFileType(String fileType) { this.fileType = fileType; }

    public String getFileSuffix() { return fileSuffix; }
    public void setFileSuffix(String fileSuffix) { this.fileSuffix = fileSuffix; }

    public String getFileMd5() { return fileMd5; }
    public void setFileMd5(String fileMd5) { this.fileMd5 = fileMd5; }

    public String getFileHref() { return fileHref; }
    public void setFileHref(String fileHref) { this.fileHref = fileHref; }

    public String getFilePath() { return filePath; }
    public void setFilePath(String filePath) { this.filePath = filePath; }

    public Long getFileParentId() { return fileParentId; }
    public void setFileParentId(Long fileParentId) { this.fileParentId = fileParentId; }

    public Integer getFileFloor() { return fileFloor; }
    public void setFileFloor(Integer fileFloor) { this.fileFloor = fileFloor; }

    public String getFileParentPath() { return fileParentPath; }
    public void setFileParentPath(String fileParentPath) { this.fileParentPath = fileParentPath; }

    public String getFileOrigUrl() { return fileOrigUrl; }
    public void setFileOrigUrl(String fileOrigUrl) { this.fileOrigUrl = fileOrigUrl; }

    public Integer getVersionNum() { return versionNum; }
    public void setVersionNum(Integer versionNum) { this.versionNum = versionNum; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }

    public String getRecycleFlag() { return recycleFlag; }
    public void setRecycleFlag(String recycleFlag) { this.recycleFlag = recycleFlag; }

    public String getFileNum() { return fileNum; }
    public void setFileNum(String fileNum) { this.fileNum = fileNum; }

    public String getLibraryFlag() { return libraryFlag; }
    public void setLibraryFlag(String libraryFlag) { this.libraryFlag = libraryFlag; }

    public Long getLibraryId() { return libraryId; }
    public void setLibraryId(Long libraryId) { this.libraryId = libraryId; }

    public String getLibraryType() { return libraryType; }
    public void setLibraryType(String libraryType) { this.libraryType = libraryType; }

    public String getIsPublic() { return isPublic; }

    public String getDescription() { return description; }

    public String getTags() { return tags; }

    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }

    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }

    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }

    public String getUpdateBy() { return updateBy; }
    public void setUpdateBy(String updateBy) { this.updateBy = updateBy; }

    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }

    public String getTenantCode() { return tenantCode; }
    public void setTenantCode(String tenantCode) { this.tenantCode = tenantCode; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }

    public String getCover() { return cover; }
    public void setCover(String cover) { this.cover = cover; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public Integer getFontSize() { return fontSize; }
    public void setFontSize(Integer fontSize) { this.fontSize = fontSize; }

    public String getTitleBackground() { return titleBackground; }
    public void setTitleBackground(String titleBackground) { this.titleBackground = titleBackground; }

    public String getBackgroundColor() { return backgroundColor; }
    public void setBackgroundColor(String backgroundColor) { this.backgroundColor = backgroundColor; }

    public String getBackgroundImageUrl() { return backgroundImageUrl; }
    public void setBackgroundImageUrl(String backgroundImageUrl) { this.backgroundImageUrl = backgroundImageUrl; }

    public String getLayout() { return layout; }
    public void setLayout(String layout) { this.layout = layout; }

    public Integer getTabNum() { return tabNum; }
    public void setTabNum(Integer tabNum) { this.tabNum = tabNum; }

    public String getLibraryCategory() { return libraryCategory; }
    public void setLibraryCategory(String libraryCategory) { this.libraryCategory = libraryCategory; }

    public String getIcon() { return icon; }
    public void setIcon(String icon) { this.icon = icon; }

    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Integer getFileExists() { return fileExists; }
    public void setFileExists(Integer fileExists) { this.fileExists = fileExists; }

    public LocalDateTime getFileExistsCheckTime() { return fileExistsCheckTime; }
    public void setFileExistsCheckTime(LocalDateTime fileExistsCheckTime) { this.fileExistsCheckTime = fileExistsCheckTime; }

    // Lombok @Builder 手动生成
    public static Builder builder() { return new Builder(); }

    public static class Builder {
        private final FileLibrary instance = new FileLibrary();

        public Builder id(Long id) { instance.id = id; return this; }
        public Builder fileName(String fileName) { instance.fileName = fileName; return this; }
        public Builder fileSize(Long fileSize) { instance.fileSize = fileSize; return this; }
        public Builder fileType(String fileType) { instance.fileType = fileType; return this; }
        public Builder fileSuffix(String fileSuffix) { instance.fileSuffix = fileSuffix; return this; }
        public Builder fileMd5(String fileMd5) { instance.fileMd5 = fileMd5; return this; }
        public Builder fileHref(String fileHref) { instance.fileHref = fileHref; return this; }
        public Builder filePath(String filePath) { instance.filePath = filePath; return this; }
        public Builder fileParentId(Long fileParentId) { instance.fileParentId = fileParentId; return this; }
        public Builder fileFloor(Integer fileFloor) { instance.fileFloor = fileFloor; return this; }
        public Builder fileParentPath(String fileParentPath) { instance.fileParentPath = fileParentPath; return this; }
        public Builder fileOrigUrl(String fileOrigUrl) { instance.fileOrigUrl = fileOrigUrl; return this; }
        public Builder versionNum(Integer versionNum) { instance.versionNum = versionNum; return this; }
        public Builder delFlag(String delFlag) { instance.delFlag = delFlag; return this; }
        public Builder recycleFlag(String recycleFlag) { instance.recycleFlag = recycleFlag; return this; }
        public Builder fileNum(String fileNum) { instance.fileNum = fileNum; return this; }
        public Builder libraryFlag(String libraryFlag) { instance.libraryFlag = libraryFlag; return this; }
        public Builder libraryId(Long libraryId) { instance.libraryId = libraryId; return this; }
        public Builder libraryType(String libraryType) { instance.libraryType = libraryType; return this; }
        public Builder isPublic(String isPublic) { instance.isPublic = isPublic; return this; }
        public Builder description(String description) { instance.description = description; return this; }
        public Builder tags(String tags) { instance.tags = tags; return this; }
        public Builder sortOrder(Integer sortOrder) { instance.sortOrder = sortOrder; return this; }
        public Builder createBy(String createBy) { instance.createBy = createBy; return this; }
        public Builder createTime(LocalDateTime createTime) { instance.createTime = createTime; return this; }
        public Builder updateBy(String updateBy) { instance.updateBy = updateBy; return this; }
        public Builder updateTime(LocalDateTime updateTime) { instance.updateTime = updateTime; return this; }
        public Builder tenantCode(String tenantCode) { instance.tenantCode = tenantCode; return this; }
        public Builder remark(String remark) { instance.remark = remark; return this; }
        public Builder cover(String cover) { instance.cover = cover; return this; }
        public Builder title(String title) { instance.title = title; return this; }
        public Builder fontSize(Integer fontSize) { instance.fontSize = fontSize; return this; }
        public Builder titleBackground(String titleBackground) { instance.titleBackground = titleBackground; return this; }
        public Builder backgroundColor(String backgroundColor) { instance.backgroundColor = backgroundColor; return this; }
        public Builder backgroundImageUrl(String backgroundImageUrl) { instance.backgroundImageUrl = backgroundImageUrl; return this; }
        public Builder layout(String layout) { instance.layout = layout; return this; }
        public Builder tabNum(Integer tabNum) { instance.tabNum = tabNum; return this; }
        public Builder libraryCategory(String libraryCategory) { instance.libraryCategory = libraryCategory; return this; }
        public Builder icon(String icon) { instance.icon = icon; return this; }
        public Builder color(String color) { instance.color = color; return this; }
        public Builder status(String status) { instance.status = status; return this; }
        public Builder fileExists(Integer fileExists) { instance.fileExists = fileExists; return this; }
        public Builder fileExistsCheckTime(LocalDateTime fileExistsCheckTime) { instance.fileExistsCheckTime = fileExistsCheckTime; return this; }

        public FileLibrary build() { return instance; }
    }

    // Lombok @NoArgsConstructor / @AllArgsConstructor 手动生成
    public FileLibrary() {}

    public FileLibrary(Long id, String fileName, Long fileSize, String fileType, String fileSuffix,
                      String fileHref, String filePath, Long fileParentId, Integer fileFloor,
                      String fileParentPath, String fileOrigUrl, Integer versionNum, String delFlag,
                      String recycleFlag, String fileNum, String libraryFlag, Long libraryId,
                      String libraryType, String isPublic, String description, String tags, Integer sortOrder,
                      String createBy, LocalDateTime createTime, String updateBy, LocalDateTime updateTime,
                      String tenantCode, String remark, String cover, String title, Integer fontSize,
                      String titleBackground, String backgroundColor, String backgroundImageUrl, String layout,
                      Integer tabNum, String libraryCategory, String icon, String color, String status,
                      Integer fileExists, LocalDateTime fileExistsCheckTime) {
        this.id = id;
        this.fileName = fileName;
        this.fileSize = fileSize;
        this.fileType = fileType;
        this.fileSuffix = fileSuffix;
        this.fileHref = fileHref;
        this.filePath = filePath;
        this.fileParentId = fileParentId;
        this.fileFloor = fileFloor;
        this.fileParentPath = fileParentPath;
        this.fileOrigUrl = fileOrigUrl;
        this.versionNum = versionNum;
        this.delFlag = delFlag;
        this.recycleFlag = recycleFlag;
        this.fileNum = fileNum;
        this.libraryFlag = libraryFlag;
        this.libraryId = libraryId;
        this.libraryType = libraryType;
        this.isPublic = isPublic;
        this.description = description;
        this.tags = tags;
        this.sortOrder = sortOrder;
        this.createBy = createBy;
        this.createTime = createTime;
        this.updateBy = updateBy;
        this.updateTime = updateTime;
        this.tenantCode = tenantCode;
        this.remark = remark;
        this.cover = cover;
        this.title = title;
        this.fontSize = fontSize;
        this.titleBackground = titleBackground;
        this.backgroundColor = backgroundColor;
        this.backgroundImageUrl = backgroundImageUrl;
        this.layout = layout;
        this.tabNum = tabNum;
        this.libraryCategory = libraryCategory;
        this.icon = icon;
        this.color = color;
        this.status = status;
        this.fileExists = fileExists;
        this.fileExistsCheckTime = fileExistsCheckTime;
    }

    // Lombok @Data 手动生成的 equals/hashCode/toString
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof FileLibrary)) return false;
        FileLibrary that = (FileLibrary) o;
        return id != null && id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "FileLibrary{id=" + id + ", fileName='" + fileName + "', fileType='" + fileType + "'}";
    }

    // ==================== 文件类型常量 ====================

    /** 文件 */
    public static final String TYPE_FILE = "file";

    /** 文件夹 */
    public static final String TYPE_FOLDER = "folder";

    // ==================== 标志常量 ====================

    public static final String FLAG_YES = "1";
    public static final String FLAG_NO = "0";

    // ==================== 聚合根业务方法 ====================

    /**
     * 20260402-创建文件
     *
     * @param fileName 文件名称
     * @param fileSize 文件大小
     * @param fileType 文件类型
     * @param fileSuffix 文件后缀
     * @param filePath 存储路径
     * @param parentId 父目录ID
     * @param floor 层级
     * @param creator 创建人
     * @param tenantCode 租户编码
     * @return 新的文件库实体
     */
    public static FileLibrary createFile(String fileName, Long fileSize, String fileType,
                                          String fileSuffix, String filePath, Long parentId,
                                          Integer floor, String creator, String tenantCode) {
        return FileLibrary.builder()
                .fileName(fileName)
                .fileSize(fileSize)
                .fileType(fileType)
                .fileSuffix(fileSuffix)
                .filePath(filePath)
                .fileParentId(parentId)
                .fileFloor(floor)
                .versionNum(1)
                .delFlag(FLAG_NO)
                .recycleFlag(FLAG_NO)
                .isPublic(FLAG_NO)
                .createBy(creator)
                .createTime(LocalDateTime.now())
                .tenantCode(tenantCode)
                .build();
    }

    /**
     * 20260402-创建文件夹
     *
     * @param folderName 文件夹名称
     * @param parentId 父目录ID
     * @param floor 层级
     * @param parentPath 父路径
     * @param creator 创建人
     * @param tenantCode 租户编码
     * @return 新的文件库实体
     */
    public static FileLibrary createFolder(String folderName, Long parentId, Integer floor,
                                           String parentPath, String creator, String tenantCode) {
        return FileLibrary.builder()
                .fileName(folderName)
                .fileType(TYPE_FOLDER)
                .fileParentId(parentId)
                .fileFloor(floor)
                .fileParentPath(parentPath)
                .versionNum(1)
                .delFlag(FLAG_NO)
                .recycleFlag(FLAG_NO)
                .isPublic(FLAG_NO)
                .createBy(creator)
                .createTime(LocalDateTime.now())
                .tenantCode(tenantCode)
                .build();
    }

    /**
     * 20260402-检查是否为文件夹
     *
     * @return true 表示是文件夹
     */
    public boolean isFolder() {
        return TYPE_FOLDER.equals(fileType);
    }

    /**
     * 20260402-检查是否为文件
     *
     * @return true 表示是文件
     */
    public boolean isFile() {
        return !isFolder();
    }

    /**
     * 20260402-检查是否已删除
     *
     * @return true 表示已删除
     */
    public boolean isDeleted() {
        return FLAG_YES.equals(delFlag);
    }

    /**
     * 20260402-检查是否在回收站
     *
     * @return true 表示在回收站
     */
    public boolean isInRecycleBin() {
        return FLAG_YES.equals(recycleFlag);
    }

    /**
     * 20260402-检查是否为公开文件
     *
     * @return true 表示公开
     */
    public boolean isPublic() {
        return FLAG_YES.equals(isPublic);
    }

    /**
     * 20260402-标记删除
     */
    public void markDeleted() {
        this.delFlag = FLAG_YES;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 20260402-移入回收站
     */
    public void moveToRecycleBin() {
        this.recycleFlag = FLAG_YES;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 20260402-从回收站恢复
     */
    public void restoreFromRecycleBin() {
        this.recycleFlag = FLAG_NO;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 20260402-永久删除
     */
    public void permanentDelete() {
        this.delFlag = FLAG_YES;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 20260402-重命名
     *
     * @param newName 新名称
     */
    public void rename(String newName) {
        if (newName != null && !newName.isEmpty()) {
            this.fileName = newName;
            this.updateTime = LocalDateTime.now();
        }
    }

    /**
     * 20260402-移动文件
     *
     * @param newParentId 新父目录ID
     * @param newFloor 新层级
     * @param newParentPath 新父路径
     */
    public void moveTo(Long newParentId, Integer newFloor, String newParentPath) {
        this.fileParentId = newParentId;
        this.fileFloor = newFloor;
        this.fileParentPath = newParentPath;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 20260402-更新文件大小
     *
     * @param newSize 新大小
     */
    public void updateSize(Long newSize) {
        this.fileSize = newSize;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 20260402-递增版本号
     */
    public void incrementVersion() {
        if (this.versionNum == null) {
            this.versionNum = 1;
        } else {
            this.versionNum++;
        }
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 20260402-设置公开属性
     *
     * @param isPublic 是否公开
     */
    public void setPublic(boolean isPublic) {
        this.isPublic = isPublic ? FLAG_YES : FLAG_NO;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 20260402-设置描述
     *
     * @param description 描述内容
     */
    public void setDescription(String description) {
        this.description = description;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 20260402-设置标签
     *
     * @param tags 标签（JSON格式）
     */
    public void setTags(String tags) {
        this.tags = tags;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 20260402-设置文件URL
     *
     * @param href 访问URL
     * @param origUrl 原始URL
     */
    public void setFileUrls(String href, String origUrl) {
        this.fileHref = href;
        this.fileOrigUrl = origUrl;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 20260402-获取文件扩展名
     *
     * @return 扩展名（不含点）
     */
    public String getExtension() {
        if (fileSuffix == null || fileSuffix.isEmpty()) {
            return "";
        }
        return fileSuffix.startsWith(".") ? fileSuffix.substring(1) : fileSuffix;
    }

    /**
     * 20260402-获取可读的文件大小
     *
     * @return 可读的文件大小字符串
     */
    public String getReadableSize() {
        if (fileSize == null || fileSize <= 0) {
            return "0 B";
        }

        String[] units = {"B", "KB", "MB", "GB", "TB"};
        int unitIndex = 0;
        double size = fileSize.doubleValue();

        while (size >= 1024 && unitIndex < units.length - 1) {
            size /= 1024;
            unitIndex++;
        }

        return String.format("%.2f %s", size, units[unitIndex]);
    }

    /**
     * 20260402-获取完整路径
     *
     * @return 完整路径
     */
    public String getFullPath() {
        if (fileParentPath == null || fileParentPath.isEmpty()) {
            return "/" + fileName;
        }
        return fileParentPath + "/" + fileName;
    }

    /**
     * 20260402-检查是否可以移动到目标目录
     *
     * @param targetParentId 目标父目录ID
     * @return true 表示可以移动
     */
    public boolean canMoveTo(Long targetParentId) {
        if (this.id.equals(targetParentId)) {
            return false;
        }
        if (!isFolder()) {
            return true;
        }
        return true;
    }

    /**
     * 20260402-检查是否可以被当前用户删除
     *
     * @param userId 用户ID
     * @param isOwner 是否为所有者
     * @return true 表示可以删除
     */
    public boolean canBeDeletedBy(String userId, boolean isOwner) {
        if (isDeleted()) {
            return false;
        }
        return isOwner || FLAG_NO.equals(isPublic);
    }
}
