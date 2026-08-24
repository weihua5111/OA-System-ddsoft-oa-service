package org.flowengine.filemanager.application.filemanager.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

import java.io.Serializable;
import java.util.List;

/**
 * 20260328-陈伟华-文件上传请求 DTO
 *
 * @author 陈伟华
 */
@Schema(description = "文件上传请求")
public class FeFileUploadDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "上传方式：local=本地存储，oss=对象存储")
    private String uploadType = "local";

    @Schema(description = "文件名称")
    private String fileName;

    @Schema(description = "文件大小")
    private Long fileSize;

    @Schema(description = "文件类型")
    private String fileType;

    @Schema(description = "文件后缀")
    private String fileSuffix;

    @Schema(description = "父目录ID（null=根目录）")
    private Long fileParentId;

    @Schema(description = "所属知识库ID")
    private Long libraryId;

    @Schema(description = "是否公开（0=否 1=是）")
    private String isPublic = "0";

    @Schema(description = "文件描述")
    private String description;

    @Schema(description = "标签")
    private String tags;

    @Schema(description = "权限授权对象列表")
    private List<FeFileAuthGrantDTO> authGrants;

    public FeFileUploadDTO() {}

    public FeFileUploadDTO(String uploadType, String fileName, Long fileSize, String fileType,
                          String fileSuffix, Long fileParentId, Long libraryId, String isPublic,
                          String description, String tags, List<FeFileAuthGrantDTO> authGrants) {
        this.uploadType = uploadType != null ? uploadType : "local";
        this.fileName = fileName;
        this.fileSize = fileSize;
        this.fileType = fileType;
        this.fileSuffix = fileSuffix;
        this.fileParentId = fileParentId;
        this.libraryId = libraryId;
        this.isPublic = isPublic != null ? isPublic : "0";
        this.description = description;
        this.tags = tags;
        this.authGrants = authGrants;
    }

    // Getter/Setter
    public String getUploadType() { return uploadType; }
    public void setUploadType(String uploadType) { this.uploadType = uploadType != null ? uploadType : "local"; }

    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }

    public Long getFileSize() { return fileSize; }
    public void setFileSize(Long fileSize) { this.fileSize = fileSize; }

    public String getFileType() { return fileType; }
    public void setFileType(String fileType) { this.fileType = fileType; }

    public String getFileSuffix() { return fileSuffix; }
    public void setFileSuffix(String fileSuffix) { this.fileSuffix = fileSuffix; }

    public Long getFileParentId() { return fileParentId; }
    public void setFileParentId(Long fileParentId) { this.fileParentId = fileParentId; }

    public Long getLibraryId() { return libraryId; }
    public void setLibraryId(Long libraryId) { this.libraryId = libraryId; }

    public String getIsPublic() { return isPublic; }
    public void setIsPublic(String isPublic) { this.isPublic = isPublic != null ? isPublic : "0"; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getTags() { return tags; }
    public void setTags(String tags) { this.tags = tags; }

    public List<FeFileAuthGrantDTO> getAuthGrants() { return authGrants; }
    public void setAuthGrants(List<FeFileAuthGrantDTO> authGrants) { this.authGrants = authGrants; }
}
