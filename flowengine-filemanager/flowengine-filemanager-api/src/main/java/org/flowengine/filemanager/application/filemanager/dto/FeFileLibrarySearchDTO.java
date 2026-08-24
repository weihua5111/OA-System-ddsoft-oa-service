package org.flowengine.filemanager.application.filemanager.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

/**
 * 20260428-文库内搜索请求 DTO
 */
@Schema(description = "文库内搜索请求")
public class FeFileLibrarySearchDTO {

    @NotBlank(message = "文库ID不能为空")
    @Schema(description = "文库ID", required = true)
    private Long libraryId;

    @NotBlank(message = "搜索关键词不能为空")
    @Schema(description = "搜索关键词", required = true)
    private String keyword;

    @Positive(message = "页码必须为正数")
    @Schema(description = "页码")
    private Integer pageNo;

    @Positive(message = "每页条数必须为正数")
    @Schema(description = "每页条数")
    private Integer pageSize;

    public FeFileLibrarySearchDTO() {
        this.pageNo = 1;
        this.pageSize = 20;
    }

    public FeFileLibrarySearchDTO(Long libraryId, String keyword, Integer pageNo, Integer pageSize) {
        this.libraryId = libraryId;
        this.keyword = keyword;
        this.pageNo = pageNo != null && pageNo >= 1 ? pageNo : 1;
        this.pageSize = pageSize != null && pageSize >= 1 ? pageSize : 20;
    }

    public Long getLibraryId() { return libraryId; }
    public void setLibraryId(Long libraryId) { this.libraryId = libraryId; }

    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }

    public Integer getPageNo() { return pageNo != null ? pageNo : 1; }
    public void setPageNo(Integer pageNo) {
        this.pageNo = pageNo != null && pageNo >= 1 ? pageNo : 1;
    }

    public Integer getPageSize() { return pageSize != null ? pageSize : 20; }
    public void setPageSize(Integer pageSize) {
        this.pageSize = pageSize != null && pageSize >= 1 ? pageSize : 20;
    }
}
