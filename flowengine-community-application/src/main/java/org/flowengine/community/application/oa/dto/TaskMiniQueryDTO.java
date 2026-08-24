package org.flowengine.community.application.oa.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * TaskMini 任务列表查询DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class TaskMiniQueryDTO {

    /** 关键词搜索 */
    private String keyword;

    /** 任务状态: 0全部 1待分配 2未开始 3进行中 4已超时 5已完成 9已暂停 */
    private Integer status;

    /** 紧急程度: normal/urgent/critical */
    private String emergenry;

    /** 优先级: 1-5 */
    private Integer priority;

    /** 参与类型: createBy-我创建的/member-我参与的/copyTo-抄送给我的 */
    private String relatedType;

    /** 任务类型 */
    private String type;

    /** 起始日期 */
    private LocalDateTime beginCreateDate;

    /** 结束日期 */
    private LocalDateTime endCreateDate;

    /** 起始截止日期 */
    private LocalDateTime beginDeadline;

    /** 结束截止日期 */
    private LocalDateTime endDeadline;

    /** 项目ID */
    private String projectId;

    /** 阶段ID */
    private String stageId;

    /** 标签 */
    private String label;

    /** 页码 */
    private Integer pageNo = 1;

    /** 每页大小 */
    private Integer pageSize = 20;

    public TaskMiniQueryDTO() {
    }

    public String getKeyword() {
        return keyword;
    }

    public void setKeyword(String keyword) {
        this.keyword = keyword;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public String getEmergenry() {
        return emergenry;
    }

    public void setEmergenry(String emergenry) {
        this.emergenry = emergenry;
    }

    public Integer getPriority() {
        return priority;
    }

    public void setPriority(Integer priority) {
        this.priority = priority;
    }

    public String getRelatedType() {
        return relatedType;
    }

    public void setRelatedType(String relatedType) {
        this.relatedType = relatedType;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public LocalDateTime getBeginCreateDate() {
        return beginCreateDate;
    }

    public void setBeginCreateDate(LocalDateTime beginCreateDate) {
        this.beginCreateDate = beginCreateDate;
    }

    public LocalDateTime getEndCreateDate() {
        return endCreateDate;
    }

    public void setEndCreateDate(LocalDateTime endCreateDate) {
        this.endCreateDate = endCreateDate;
    }

    public LocalDateTime getBeginDeadline() {
        return beginDeadline;
    }

    public void setBeginDeadline(LocalDateTime beginDeadline) {
        this.beginDeadline = beginDeadline;
    }

    public LocalDateTime getEndDeadline() {
        return endDeadline;
    }

    public void setEndDeadline(LocalDateTime endDeadline) {
        this.endDeadline = endDeadline;
    }

    public String getProjectId() {
        return projectId;
    }

    public void setProjectId(String projectId) {
        this.projectId = projectId;
    }

    public String getStageId() {
        return stageId;
    }

    public void setStageId(String stageId) {
        this.stageId = stageId;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }

    public Integer getPageNo() {
        return pageNo;
    }

    public void setPageNo(Integer pageNo) {
        this.pageNo = pageNo;
    }

    public Integer getPageSize() {
        return pageSize;
    }

    public void setPageSize(Integer pageSize) {
        this.pageSize = pageSize;
    }
}
