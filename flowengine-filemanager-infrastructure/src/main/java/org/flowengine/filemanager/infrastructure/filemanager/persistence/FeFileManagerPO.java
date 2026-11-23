package org.flowengine.filemanager.infrastructure.filemanager.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20260328-陈伟华-文件管理 PO
 */
@Data
@TableName("fe_file_manager")
public class FeFileManagerPO implements Serializable {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private String fileName;

    private Long fileSize;

    private String fileType = "folder";

    private String fileSuffix;

    /** 文件 MD5（秒传 / 去重） */
    private String fileMd5;

    private String fileHref;

    private String filePath;

    private Long fileParentId;

    private Integer fileFloor;

    private String fileParentPath;

    private String fileOrigUrl;

    private Integer versionNum;

    @TableLogic
    private String delFlag;

    private String recycleFlag;

    private String fileNum;

    private String libraryFlag;

    private Long libraryId;

    private String isPublic;

    private String description;

    private String tags;

    private String coverUrl;

    private String icon;

    private String color;

    private String libraryType;

    private Integer sortOrder;

    private String status;

    private String remark;

    /** 20260428-是否置顶 (0=否, 1=是) */
    private String isTop;

    /** 20260428-下载次数 */
    private Integer download;

    /** 20260603-浏览次数 */
    private Integer browseCount;

    /** ✅ 20260604-100%对齐：文库配置-封面 */
    private String cover;

    /** ✅ 20260604-100%对齐：文库配置-标题 */
    private String title;

    /** ✅ 20260604-100%对齐：文库配置-字号 */
    private Integer fontSize;

    /** ✅ 20260604-100%对齐：文库配置-标题背景 */
    private String titleBackground;

    /** ✅ 20260604-100%对齐：文库配置-背景色 */
    private String backgroundColor;

    /** ✅ 20260604-100%对齐：文库配置-背景图片 */
    private String backgroundImageUrl;

    /** ✅ 20260604-100%对齐：文库配置-布局 */
    private String layout;

    /** ✅ 20260604-100%对齐：文库配置-Tab数量 */
    private Integer tabNum;

    /** ✅ 20260604-100%对齐：文库配置-分类 */
    private String libraryCategory;

    /** ✅ 20260910-物理文件是否存在: 1-存在, 0-不存在, null-未检查 */
    private Integer fileExists;

    /** ✅ 20260910-文件存在状态检查时间 */
    private LocalDateTime fileExistsCheckTime;

    /**
     * 20261123-chenweihua-临时态：1=统一入口已上传但未被任何业务登记，72h 后由定时任务回收；
     * 0=已确认（业务登记成功）或历史数据。
     */
    private Integer temp;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    private String tenantCode;

    // Lombok @Data 手动生成方法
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
    
    public String getIsPublic() { return isPublic; }
    public void setIsPublic(String isPublic) { this.isPublic = isPublic; }
    
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    
    public String getTags() { return tags; }
    public void setTags(String tags) { this.tags = tags; }

    public String getCoverUrl() { return coverUrl; }
    public void setCoverUrl(String coverUrl) { this.coverUrl = coverUrl; }

    public String getIcon() { return icon; }
    public void setIcon(String icon) { this.icon = icon; }

    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }

    public String getLibraryType() { return libraryType; }
    public void setLibraryType(String libraryType) { this.libraryType = libraryType; }

    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }

    /** 20260428-是否置顶 */
    public String getIsTop() { return isTop; }
    public void setIsTop(String isTop) { this.isTop = isTop; }

    /** 20260428-下载次数 */
    public Integer getDownload() { return download; }
    public void setDownload(Integer download) { this.download = download; }

    /** 20260603-浏览次数 */
    public Integer getBrowseCount() { return browseCount; }
    public void setBrowseCount(Integer browseCount) { this.browseCount = browseCount; }

    /** ✅ 20260604-100%对齐：文库配置-封面 */
    public String getCover() { return cover; }
    public void setCover(String cover) { this.cover = cover; }

    /** ✅ 20260604-100%对齐：文库配置-标题 */
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    /** ✅ 20260604-100%对齐：文库配置-字号 */
    public Integer getFontSize() { return fontSize; }
    public void setFontSize(Integer fontSize) { this.fontSize = fontSize; }

    /** ✅ 20260604-100%对齐：文库配置-标题背景 */
    public String getTitleBackground() { return titleBackground; }
    public void setTitleBackground(String titleBackground) { this.titleBackground = titleBackground; }

    /** ✅ 20260604-100%对齐：文库配置-背景色 */
    public String getBackgroundColor() { return backgroundColor; }
    public void setBackgroundColor(String backgroundColor) { this.backgroundColor = backgroundColor; }

    /** ✅ 20260604-100%对齐：文库配置-背景图片 */
    public String getBackgroundImageUrl() { return backgroundImageUrl; }
    public void setBackgroundImageUrl(String backgroundImageUrl) { this.backgroundImageUrl = backgroundImageUrl; }

    /** ✅ 20260604-100%对齐：文库配置-布局 */
    public String getLayout() { return layout; }
    public void setLayout(String layout) { this.layout = layout; }

    /** ✅ 20260604-100%对齐：文库配置-Tab数量 */
    public Integer getTabNum() { return tabNum; }
    public void setTabNum(Integer tabNum) { this.tabNum = tabNum; }

    /** ✅ 20260604-100%对齐：文库配置-分类 */
    public String getLibraryCategory() { return libraryCategory; }
    public void setLibraryCategory(String libraryCategory) { this.libraryCategory = libraryCategory; }

    /** ✅ 20260910-物理文件是否存在 */
    public Integer getFileExists() { return fileExists; }
    public void setFileExists(Integer fileExists) { this.fileExists = fileExists; }

    /** ✅ 20260910-文件存在状态检查时间 */
    public LocalDateTime getFileExistsCheckTime() { return fileExistsCheckTime; }
    public void setFileExistsCheckTime(LocalDateTime fileExistsCheckTime) { this.fileExistsCheckTime = fileExistsCheckTime; }

    /** 20261123-chenweihua-临时态标记（1=待业务登记） */
    public Integer getTemp() { return temp; }
    public void setTemp(Integer temp) { this.temp = temp; }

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
    
    @Override
    public String toString() {
        return "FeFileManagerPO{id=" + id + ", fileName='" + fileName + "', fileParentId=" + fileParentId + "}";
    }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof FeFileManagerPO)) return false;
        FeFileManagerPO that = (FeFileManagerPO) o;
        return id != null && id.equals(that.id);
    }
    
    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}