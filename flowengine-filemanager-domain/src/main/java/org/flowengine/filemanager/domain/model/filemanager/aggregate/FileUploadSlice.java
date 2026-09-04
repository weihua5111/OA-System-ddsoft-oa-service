package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 文件分片上传记录领域模型
 * 
 * 开发时间：2026-09-04
 * 职责：表示文件分片上传的记录信息
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FileUploadSlice {
    
    private Long id;
    private String uploadId;
    private String fileName;
    private Long fileSize;
    private String fileSuffix;
    private String fileType;
    private Integer sliceIndex;
    private Long sliceSize;
    private String slicePath;
    private String sliceHash;
    private Integer chunkTotal;
    private Integer chunkUploaded;
    private String status;
    private String createBy;
    private LocalDateTime createTime;
    private LocalDateTime expireTime;
    
    public static final String STATUS_UPLOADING = "uploading";
    public static final String STATUS_MERGED = "merged";
    public static final String STATUS_FAILED = "failed";
    
    /**
     * 判断是否上传完成
     */
    public boolean isUploadComplete() {
        return chunkUploaded != null && chunkTotal != null && chunkUploaded >= chunkTotal;
    }
    
    /**
     * 判断是否已过期
     */
    public boolean isExpired() {
        return expireTime != null && LocalDateTime.now().isAfter(expireTime);
    }
}