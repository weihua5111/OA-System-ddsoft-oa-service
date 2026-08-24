package org.flowengine.workflow.application.portal.dto;

/**
 * 笔记查询请求对象
 *
 * @author ChenWeihua
 * @since 2026-04-02
 */
public class NoteQueryDTO {

    private Integer pageNo;
    private Integer pageSize;
    private String searchGlobal;
    private String delFlag;

    public NoteQueryDTO() {
        this.pageNo = 1;
        this.pageSize = 20;
    }

    public NoteQueryDTO(Integer pageNo, Integer pageSize, String searchGlobal, String delFlag) {
        this.pageNo = pageNo != null ? pageNo : 1;
        this.pageSize = pageSize != null ? pageSize : 20;
        this.searchGlobal = searchGlobal;
        this.delFlag = delFlag;
    }

    public Integer getPageNo() { return pageNo; }
    public void setPageNo(Integer pageNo) { this.pageNo = pageNo; }
    public Integer getPageSize() { return pageSize; }
    public void setPageSize(Integer pageSize) { this.pageSize = pageSize; }
    public String getSearchGlobal() { return searchGlobal; }
    public void setSearchGlobal(String searchGlobal) { this.searchGlobal = searchGlobal; }
    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
    public int getOffset() {
        return (pageNo - 1) * pageSize;
    }
}
