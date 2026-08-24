package org.flowengine.search.application.search.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.experimental.Accessors;

import java.io.Serializable;

/**
 * 搜索请求DTO
 *
 * @author 陈伟华
 */
@Accessors(chain = true)
public class SearchRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 搜索关键词 */
    @NotBlank(message = "关键词不能为空")
    private String keyword;

    /** 搜索类型(ALL/IM/PROJECT/TASK/MEETING/FORM/DOC) */
    private String searchType;

    /** 来源模块 */
    private String sourceModule;

    /** 页码 */
    @Min(value = 1, message = "页码最小为1")
    private Integer page;

    /** 每页数量 */
    @Min(value = 1, message = "每页数量最小为1")
    @Max(value = 100, message = "每页数量最大为100")
    private Integer pageSize;

    /** 开始时间 */
    private String startDate;

    /** 结束时间 */
    private String endDate;

    public SearchRequest() {
        this.searchType = "ALL";
        this.page = 1;
        this.pageSize = 20;
    }

    public String getKeyword() {
        return keyword;
    }

    public void setKeyword(String keyword) {
        this.keyword = keyword;
    }

    public String getSearchType() {
        return searchType;
    }

    public void setSearchType(String searchType) {
        this.searchType = searchType != null ? searchType : "ALL";
    }

    public String getSourceModule() {
        return sourceModule;
    }

    public void setSourceModule(String sourceModule) {
        this.sourceModule = sourceModule;
    }

    public Integer getPage() {
        return page;
    }

    public void setPage(Integer page) {
        this.page = page != null ? page : 1;
    }

    public Integer getPageSize() {
        return pageSize;
    }

    public void setPageSize(Integer pageSize) {
        this.pageSize = pageSize != null ? pageSize : 20;
    }

    public String getStartDate() {
        return startDate;
    }

    public void setStartDate(String startDate) {
        this.startDate = startDate;
    }

    public String getEndDate() {
        return endDate;
    }

    public void setEndDate(String endDate) {
        this.endDate = endDate;
    }
}