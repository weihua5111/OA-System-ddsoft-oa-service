package org.flowengine.application.oa.task.dto;

import jakarta.validation.constraints.NotBlank;
import java.io.Serializable;
import java.util.List;
import java.util.Objects;

/**
 * 任务查询DTO
 */
public class TaskQueryDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 页码 */
    private Integer pageNo = 1;

    /** 每页条数 */
    private Integer pageSize = 20;

    /** 关键词搜索 */
    private String title;

    /** 状态 */
    private Integer status;

    /** 优先级 */
    private Integer priority;

    /** 参与类型 */
    private String joinType;

    /** 搜索用户ID列表 */
    private List<String> searchUsers;

    /** 节点ID */
    private String nodeId;

    /** 项目ID */
    private String projectId;

    /** 搜索用户ID */
    private String searchUserId;

    /** 创建人 */
    private String createBy;

    /** 类型 */
    private String type;

    /** 紧急程度 */
    private String emergenry;

    /** 收藏标记 */
    private String favorites;

    /** 排序类型 */
    private String orderByType;

    /** 排序紧急程度 */
    private String orderByEmergenry;

    /** 排序优先级 */
    private String orderByPriority;

    public TaskQueryDTO() {}

    public Integer getPageNo() { return pageNo; }
    public void setPageNo(Integer pageNo) { this.pageNo = pageNo; }

    public Integer getPageSize() { return pageSize; }
    public void setPageSize(Integer pageSize) { this.pageSize = pageSize; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }

    public Integer getPriority() { return priority; }
    public void setPriority(Integer priority) { this.priority = priority; }

    public String getJoinType() { return joinType; }
    public void setJoinType(String joinType) { this.joinType = joinType; }

    public List<String> getSearchUsers() { return searchUsers; }
    public void setSearchUsers(List<String> searchUsers) { this.searchUsers = searchUsers; }

    public String getNodeId() { return nodeId; }
    public void setNodeId(String nodeId) { this.nodeId = nodeId; }

    public String getProjectId() { return projectId; }
    public void setProjectId(String projectId) { this.projectId = projectId; }

    public String getSearchUserId() { return searchUserId; }
    public void setSearchUserId(String searchUserId) { this.searchUserId = searchUserId; }

    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getEmergenry() { return emergenry; }
    public void setEmergenry(String emergenry) { this.emergenry = emergenry; }

    public String getFavorites() { return favorites; }
    public void setFavorites(String favorites) { this.favorites = favorites; }

    public String getOrderByType() { return orderByType; }
    public void setOrderByType(String orderByType) { this.orderByType = orderByType; }

    public String getOrderByEmergenry() { return orderByEmergenry; }
    public void setOrderByEmergenry(String orderByEmergenry) { this.orderByEmergenry = orderByEmergenry; }

    public String getOrderByPriority() { return orderByPriority; }
    public void setOrderByPriority(String orderByPriority) { this.orderByPriority = orderByPriority; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        TaskQueryDTO that = (TaskQueryDTO) o;
        return Objects.equals(pageNo, that.pageNo) &&
                Objects.equals(pageSize, that.pageSize) &&
                Objects.equals(title, that.title);
    }

    @Override
    public int hashCode() {
        return Objects.hash(pageNo, pageSize, title);
    }

    @Override
    public String toString() {
        return "TaskQueryDTO{" +
                "pageNo=" + pageNo +
                ", pageSize=" + pageSize +
                ", title='" + title + '\'' +
                ", status=" + status +
                '}';
    }
}
