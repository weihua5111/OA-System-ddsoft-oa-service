package org.flowengine.community.domain.model.oa.project.aggregate;

import org.flowengine.community.domain.model.oa.project.value.EmergencyLevel;
import org.flowengine.community.domain.model.oa.project.value.MemberType;
import org.flowengine.community.domain.model.oa.project.value.ProjectStatusEnum;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 项目成员聚合根
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class ProjectMember {

    private String id;
    private String projectId;
    private Long userId;
    private String userName;
    private String userImage;
    private String userPhoto;
    private Long deptId;
    private String deptName;
    private String role;
    private MemberType type;
    private Long stageId;
    private String roleName;
    private LocalDateTime joinTime;
    private Integer sort;
    private Boolean isLeave;
    private String delFlag;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;

    public ProjectMember() {
    }

    public ProjectMember(String id) {
        this.id = id;
    }

    public static ProjectMember create(String projectId, Long userId, String userName,
                                       String role, MemberType type) {
        ProjectMember member = new ProjectMember();
        member.projectId = projectId;
        member.userId = userId;
        member.userName = userName;
        member.role = role;
        member.type = type;
        member.isLeave = false;
        member.joinTime = LocalDateTime.now();
        return member;
    }

    public void leave(String operatorId) {
        this.isLeave = true;
        this.updateBy = operatorId;
        this.updateTime = LocalDateTime.now();
    }

    public void rejoin() {
        this.isLeave = false;
        this.joinTime = LocalDateTime.now();
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getProjectId() { return projectId; }
    public void setProjectId(String projectId) { this.projectId = projectId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }
    public String getUserImage() { return userImage; }
    public void setUserImage(String userImage) { this.userImage = userImage; }
    public String getUserPhoto() { return userPhoto; }
    public void setUserPhoto(String userPhoto) { this.userPhoto = userPhoto; }
    public Long getDeptId() { return deptId; }
    public void setDeptId(Long deptId) { this.deptId = deptId; }
    public String getDeptName() { return deptName; }
    public void setDeptName(String deptName) { this.deptName = deptName; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public MemberType getType() { return type; }
    public void setType(MemberType type) { this.type = type; }
    public Long getStageId() { return stageId; }
    public void setStageId(Long stageId) { this.stageId = stageId; }
    public String getRoleName() { return roleName; }
    public void setRoleName(String roleName) { this.roleName = roleName; }
    public LocalDateTime getJoinTime() { return joinTime; }
    public void setJoinTime(LocalDateTime joinTime) { this.joinTime = joinTime; }
    public Integer getSort() { return sort; }
    public void setSort(Integer sort) { this.sort = sort; }
    public Boolean getIsLeave() { return isLeave; }
    public void setIsLeave(Boolean isLeave) { this.isLeave = isLeave; }
    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    public String getUpdateBy() { return updateBy; }
    public void setUpdateBy(String updateBy) { this.updateBy = updateBy; }
    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
}
