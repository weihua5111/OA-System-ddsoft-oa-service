package org.flowengine.filemanager.application.filemanager.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Positive;

/**
 * 20260328-陈伟华-文件查询请求 DTO
 *
 * @author 陈伟华
 */
@Schema(description = "文件查询请求")
public class FeFileQueryDTO {

    @Schema(description = "文件名称（模糊搜索）")
    private String fileName;

    @Schema(description = "文件类型")
    private String fileType;

    @Schema(description = "回收状态：0=正常 1=回收站")
    private String recycleFlag;

    @Schema(description = "知识库ID")
    private Long libraryId;

    @Schema(description = "父目录ID")
    private Long fileParentId;

    @Positive(message = "页码必须为正数")
    @Schema(description = "页码")
    private Integer pageNo;

    @Positive(message = "每页条数必须为正数")
    @Schema(description = "每页条数")
    private Integer pageSize;

    public FeFileQueryDTO() {
        this.recycleFlag = "0";
        this.pageNo = 1;
        this.pageSize = 20;
    }

    public FeFileQueryDTO(String fileName, String fileType, String recycleFlag, Long libraryId,
                         Long fileParentId, Integer pageNo, Integer pageSize) {
        this.fileName = fileName;
        this.fileType = fileType;
        this.recycleFlag = recycleFlag != null ? recycleFlag : "0";
        this.libraryId = libraryId;
        this.fileParentId = fileParentId;
        this.pageNo = pageNo != null && pageNo >= 1 ? pageNo : 1;
        this.pageSize = pageSize != null && pageSize >= 1 ? pageSize : 20;
    }

    // Getter/Setter
    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }

    public String getFileType() { return fileType; }
    public void setFileType(String fileType) { this.fileType = fileType; }

    public String getRecycleFlag() { return recycleFlag; }
    public void setRecycleFlag(String recycleFlag) {
        this.recycleFlag = recycleFlag != null ? recycleFlag : "0";
    }

    public Long getLibraryId() { return libraryId; }
    public void setLibraryId(Long libraryId) { this.libraryId = libraryId; }

    public Long getFileParentId() { return fileParentId; }
    public void setFileParentId(Long fileParentId) { this.fileParentId = fileParentId; }

    public Integer getPageNo() { return pageNo != null ? pageNo : 1; }
    public void setPageNo(Integer pageNo) {
        this.pageNo = pageNo != null && pageNo >= 1 ? pageNo : 1;
    }

    public Integer getPageSize() { return pageSize != null ? pageSize : 20; }
    public void setPageSize(Integer pageSize) {
        this.pageSize = pageSize != null && pageSize >= 1 ? pageSize : 20;
    }
}
