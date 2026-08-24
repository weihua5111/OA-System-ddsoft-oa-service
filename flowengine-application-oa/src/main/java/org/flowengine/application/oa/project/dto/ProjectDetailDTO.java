package org.flowengine.application.oa.project.dto;

import java.io.Serializable;
import java.util.List;
import java.util.Objects;

/**
 * 项目详情DTO
 */
public class ProjectDetailDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 项目ID */
    private String id;

    /** 项目编号 */
    private String projectNo;

    /** 项目名称 */
    private String name;

    /** 项目类型 */
    private String type;

    /** 类型名称 */
    private String typeName;

    /** 重要性 */
    private String important;

    /** 备注 */
    private String remarks;

    /** 项目描述 */
    private String description;

    /** 状态(0-未开始 1-进行中 2-暂停 3-已完成 4-已取消) */
    private Integer status;

    /** 状态名称 */
    private String statusName;

    /** 开始时间 */
    private String startTime;

    /** 结束时间 */
    private String endTime;

    /** 负责人ID */
    private String principal;

    /** 负责人姓名 */
    private String principalName;

    /** 负责人头像 */
    private String principalImage;

    /** 负责人部门 */
    private String principalDept;

    /** 负责人岗位 */
    private String principalPost;

    /** 项目成员列表 */
    private List<ProjectDetailMemberDTO> memberList;

    /** 关联合同ID */
    private String relatedContract;

    /** 关联合同名称 */
    private String relatedContractName;

    /** 关联客户ID */
    private String relatedCustomer;

    /** 关联客户名称 */
    private String relatedCustomerName;

    /** 附件列表 */
    private List<ProjectDetailFileDTO> fileList;

    /** 标签 */
    private String label;

    /** 颜色 */
    private String color;

    /** 收藏标记 */
    private String favorites;

    /** 订阅标记 */
    private String subscribe;

    /** 任务数量 */
    private Integer taskCount;

    /** 已完成任务数量 */
    private Integer completedTaskCount;

    /** 里程碑数量 */
    private Integer milestoneCount;

    /** 已完成里程碑数量 */
    private Integer completedMilestoneCount;

    /** 项目进度(百分比) */
    private Integer progress;

    /** 创建人 */
    private String createBy;

    /** 创建人姓名 */
    private String createByName;

    /** 创建时间 */
    private String createTime;

    /** 更新时间 */
    private String updateTime;

    public ProjectDetailDTO() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getProjectNo() { return projectNo; }
    public void setProjectNo(String projectNo) { this.projectNo = projectNo; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getTypeName() { return typeName; }
    public void setTypeName(String typeName) { this.typeName = typeName; }

    public String getImportant() { return important; }
    public void setImportant(String important) { this.important = important; }

    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }

    public String getStatusName() { return statusName; }
    public void setStatusName(String statusName) { this.statusName = statusName; }

    public String getStartTime() { return startTime; }
    public void setStartTime(String startTime) { this.startTime = startTime; }

    public String getEndTime() { return endTime; }
    public void setEndTime(String endTime) { this.endTime = endTime; }

    public String getPrincipal() { return principal; }
    public void setPrincipal(String principal) { this.principal = principal; }

    public String getPrincipalName() { return principalName; }
    public void setPrincipalName(String principalName) { this.principalName = principalName; }

    public String getPrincipalImage() { return principalImage; }
    public void setPrincipalImage(String principalImage) { this.principalImage = principalImage; }

    public String getPrincipalDept() { return principalDept; }
    public void setPrincipalDept(String principalDept) { this.principalDept = principalDept; }

    public String getPrincipalPost() { return principalPost; }
    public void setPrincipalPost(String principalPost) { this.principalPost = principalPost; }

    public List<ProjectDetailMemberDTO> getMemberList() { return memberList; }
    public void setMemberList(List<ProjectDetailMemberDTO> memberList) { this.memberList = memberList; }

    public String getRelatedContract() { return relatedContract; }
    public void setRelatedContract(String relatedContract) { this.relatedContract = relatedContract; }

    public String getRelatedContractName() { return relatedContractName; }
    public void setRelatedContractName(String relatedContractName) { this.relatedContractName = relatedContractName; }

    public String getRelatedCustomer() { return relatedCustomer; }
    public void setRelatedCustomer(String relatedCustomer) { this.relatedCustomer = relatedCustomer; }

    public String getRelatedCustomerName() { return relatedCustomerName; }
    public void setRelatedCustomerName(String relatedCustomerName) { this.relatedCustomerName = relatedCustomerName; }

    public List<ProjectDetailFileDTO> getFileList() { return fileList; }
    public void setFileList(List<ProjectDetailFileDTO> fileList) { this.fileList = fileList; }

    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }

    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }

    public String getFavorites() { return favorites; }
    public void setFavorites(String favorites) { this.favorites = favorites; }

    public String getSubscribe() { return subscribe; }
    public void setSubscribe(String subscribe) { this.subscribe = subscribe; }

    public Integer getTaskCount() { return taskCount; }
    public void setTaskCount(Integer taskCount) { this.taskCount = taskCount; }

    public Integer getCompletedTaskCount() { return completedTaskCount; }
    public void setCompletedTaskCount(Integer completedTaskCount) { this.completedTaskCount = completedTaskCount; }

    public Integer getMilestoneCount() { return milestoneCount; }
    public void setMilestoneCount(Integer milestoneCount) { this.milestoneCount = milestoneCount; }

    public Integer getCompletedMilestoneCount() { return completedMilestoneCount; }
    public void setCompletedMilestoneCount(Integer completedMilestoneCount) { this.completedMilestoneCount = completedMilestoneCount; }

    public Integer getProgress() { return progress; }
    public void setProgress(Integer progress) { this.progress = progress; }

    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }

    public String getCreateByName() { return createByName; }
    public void setCreateByName(String createByName) { this.createByName = createByName; }

    public String getCreateTime() { return createTime; }
    public void setCreateTime(String createTime) { this.createTime = createTime; }

    public String getUpdateTime() { return updateTime; }
    public void setUpdateTime(String updateTime) { this.updateTime = updateTime; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ProjectDetailDTO that = (ProjectDetailDTO) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "ProjectDetailDTO{" +
                "id='" + id + '\'' +
                ", name='" + name + '\'' +
                ", status=" + status +
                ", progress=" + progress +
                '}';
    }
}
