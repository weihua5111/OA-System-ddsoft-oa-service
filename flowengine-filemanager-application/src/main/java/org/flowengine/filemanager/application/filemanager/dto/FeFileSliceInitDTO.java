package org.flowengine.filemanager.application.filemanager.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.io.Serializable;

/**
 * 20260330-文件管理-分片上传初始化 DTO
 *
 * @author 陈伟华
 */
@Schema(description = "分片上传初始化")
public class FeFileSliceInitDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @NotBlank(message = "文件名不能为空")
    @Schema(description = "文件名")
    private String fileName;

    @NotNull(message = "文件大小不能为空")
    @Schema(description = "文件大小")
    private Long fileSize;

    @Schema(description = "文件后缀")
    private String fileSuffix;

    @Schema(description = "文件类型")
    private String fileType;

    @NotNull(message = "分片大小不能为空")
    @Schema(description = "分片大小")
    private Long sliceSize;

    @NotNull(message = "总分片数不能为空")
    @Schema(description = "总分片数")
    private Integer chunkTotal;

    @Schema(description = "文件MD5")
    private String fileHash;

    @Schema(description = "父目录ID")
    private Long parentId;

    public FeFileSliceInitDTO() {}

    public FeFileSliceInitDTO(String fileName, Long fileSize, String fileSuffix, String fileType,
                             Long sliceSize, Integer chunkTotal, String fileHash, Long parentId) {
        this.fileName = fileName;
        this.fileSize = fileSize;
        this.fileSuffix = fileSuffix;
        this.fileType = fileType;
        this.sliceSize = sliceSize;
        this.chunkTotal = chunkTotal;
        this.fileHash = fileHash;
        this.parentId = parentId;
    }

    // Getter/Setter
    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }

    public Long getFileSize() { return fileSize; }
    public void setFileSize(Long fileSize) { this.fileSize = fileSize; }

    public String getFileSuffix() { return fileSuffix; }
    public void setFileSuffix(String fileSuffix) { this.fileSuffix = fileSuffix; }

    public String getFileType() { return fileType; }
    public void setFileType(String fileType) { this.fileType = fileType; }

    public Long getSliceSize() { return sliceSize; }
    public void setSliceSize(Long sliceSize) { this.sliceSize = sliceSize; }

    public Integer getChunkTotal() { return chunkTotal; }
    public void setChunkTotal(Integer chunkTotal) { this.chunkTotal = chunkTotal; }

    public String getFileHash() { return fileHash; }
    public void setFileHash(String fileHash) { this.fileHash = fileHash; }

    public Long getParentId() { return parentId; }
    public void setParentId(Long parentId) { this.parentId = parentId; }
}
