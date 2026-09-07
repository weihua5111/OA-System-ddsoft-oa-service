package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 文件版本聚合根
 * 
 * 开发时间：2026-09-07
 * 作者：chenweihua
 * 职责：文件版本信息的领域模型
 */
@Data
@Builder
public class FileVersion {

    private Long id;
    private Long fileId;
    private Integer versionNum;
    private String fileName;
    private Long fileSize;
    private String fileSuffix;
    private String filePath;
    private String fileHref;
    private String versionType;
    private String changeDesc;
    private String createBy;
    private LocalDateTime createTime;
    private Integer isCurrent;

    /** 版本类型常量 */
    public static final String TYPE_MANUAL = "manual";
    public static final String TYPE_UPDATE = "update";

    /**
     * 是否为当前版本
     */
    public boolean isCurrent() {
        return Integer.valueOf(1).equals(isCurrent);
    }

    /**
     * 设置为当前版本
     */
    public void setCurrent() {
        this.isCurrent = 1;
    }

    /**
     * 设置为非当前版本
     */
    public void setNotCurrent() {
        this.isCurrent = 0;
    }
}
