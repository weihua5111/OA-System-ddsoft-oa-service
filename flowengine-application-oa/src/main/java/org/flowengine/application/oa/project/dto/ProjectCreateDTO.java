package org.flowengine.application.oa.project.dto;

import jakarta.validation.constraints.NotBlank;
import java.io.Serializable;
import java.util.List;
import java.util.Objects;

/**
 * 项目创建DTO
 */
public class ProjectCreateDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 项目ID（更新时使用） */
    private String id;

    /** 项目编号 */
    private String projectNo;

    /** 项目名称 */
    @NotBlank(message = "项目名称不能为空")
    private String name;

    /** 项目类型 */
    private String type;

    /** 重要性 */
    private String important;

    /** 备注 */
    private String remarks;

    /** 项目描述 */
    private String description;

    /** 状态(0-未开始 1-进行中 2-暂停 3-已完成 4-已取消) */
    private Integer status;

    /** 开始时间 */
    private String startTime;

    /** 结束时间 */
    private String endTime;

    /** 负责人ID */
    private String principal;

    /** 项目成员 */
    private List<ProjectMemberCreateDTO> memberList;

    /** 关联合同 */
    private String relatedContract;

    /** 关联客户 */
    private String relatedCustomer;

    /** 附件列表 */
    private List<FileCreateDTO> fileList;

    /** 标签 */
    private String label;

    /** 颜色 */
    private String color;

    public ProjectCreateDTO() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getProjectNo() { return projectNo; }
    public void setProjectNo(String projectNo) { this.projectNo = projectNo; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getImportant() { return important; }
    public void setImportant(String important) { this.important = important; }

    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }

    public String getStartTime() { return startTime; }
    public void setStartTime(String startTime) { this.startTime = startTime; }

    public String getEndTime() { return endTime; }
    public void setEndTime(String endTime) { this.endTime = endTime; }

    public String getPrincipal() { return principal; }
    public void setPrincipal(String principal) { this.principal = principal; }

    public List<ProjectMemberCreateDTO> getMemberList() { return memberList; }
    public void setMemberList(List<ProjectMemberCreateDTO> memberList) { this.memberList = memberList; }

    public String getRelatedContract() { return relatedContract; }
    public void setRelatedContract(String relatedContract) { this.relatedContract = relatedContract; }

    public String getRelatedCustomer() { return relatedCustomer; }
    public void setRelatedCustomer(String relatedCustomer) { this.relatedCustomer = relatedCustomer; }

    public List<FileCreateDTO> getFileList() { return fileList; }
    public void setFileList(List<FileCreateDTO> fileList) { this.fileList = fileList; }

    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }

    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ProjectCreateDTO that = (ProjectCreateDTO) o;
        return Objects.equals(id, that.id) && Objects.equals(name, that.name);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name);
    }

    @Override
    public String toString() {
        return "ProjectCreateDTO{" +
                "id='" + id + '\'' +
                ", name='" + name + '\'' +
                ", type='" + type + '\'' +
                ", status=" + status +
                '}';
    }
}

/**
 * 文件创建DTO
 */
class FileCreateDTO implements Serializable {
    private static final long serialVersionUID = 1L;
    private String fileName;
    private String filePath;

    public FileCreateDTO() {}

    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }

    public String getFilePath() { return filePath; }
    public void setFilePath(String filePath) { this.filePath = filePath; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        FileCreateDTO that = (FileCreateDTO) o;
        return Objects.equals(fileName, that.fileName) && Objects.equals(filePath, that.filePath);
    }

    @Override
    public int hashCode() { return Objects.hash(fileName, filePath); }

    @Override
    public String toString() { return "FileCreateDTO{fileName='" + fileName + "'}"; }
}
