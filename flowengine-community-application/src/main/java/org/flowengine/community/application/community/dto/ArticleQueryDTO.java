package org.flowengine.community.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 文章查询DTO
 */
@Schema(description = "文章查询")
public class ArticleQueryDTO {

    @Schema(description = "关键词")
    private String keyword;

    @Schema(description = "栏目ID")
    private String columnId;

    @Schema(description = "分类ID")
    private String classId;

    @Schema(description = "用户ID")
    private String userId;

    /** 审核状态：0待审批 1审批通过 2审批退回 */
    @Schema(description = "审核状态")
    private String auditStatus;

    /** 置顶状态 */
    @Schema(description = "置顶状态")
    private String topFlag;

    /** 加精状态 */
    @Schema(description = "加精状态")
    private String eliteFlag;

    @Schema(description = "页码")
    private int pageNo;

    @Schema(description = "每页条数")
    private int pageSize;

    public ArticleQueryDTO() {
    }

    public String getKeyword() {
        return keyword;
    }

    public void setKeyword(String keyword) {
        this.keyword = keyword;
    }

    public String getColumnId() {
        return columnId;
    }

    public void setColumnId(String columnId) {
        this.columnId = columnId;
    }

    public String getClassId() {
        return classId;
    }

    public void setClassId(String classId) {
        this.classId = classId;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getAuditStatus() {
        return auditStatus;
    }

    public void setAuditStatus(String auditStatus) {
        this.auditStatus = auditStatus;
    }

    public String getTopFlag() {
        return topFlag;
    }

    public void setTopFlag(String topFlag) {
        this.topFlag = topFlag;
    }

    public String getEliteFlag() {
        return eliteFlag;
    }

    public void setEliteFlag(String eliteFlag) {
        this.eliteFlag = eliteFlag;
    }

    public int getPageNo() {
        return pageNo;
    }

    public void setPageNo(int pageNo) {
        this.pageNo = pageNo;
    }

    public int getPageSize() {
        return pageSize;
    }

    public void setPageSize(int pageSize) {
        this.pageSize = pageSize;
    }
}
