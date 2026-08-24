package org.flowengine.admin.facade.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 员工DTO
 *
 * @author ChenWeihua
 */
@Schema(description = "员工信息")
public class EmployeeDTO {

    @Schema(description = "员工ID")
    private String id;

    @Schema(description = "用户ID")
    private Long userId;

    @Schema(description = "昵称")
    private String personnelName;

    @Schema(description = "登录账号")
    private String loginName;

    @Schema(description = "手机号")
    private String phone;

    @Schema(description = "邮箱")
    private String email;

    @Schema(description = "性别: 0-未知 1-男 2-女")
    private String gender;

    @Schema(description = "民族")
    private String nation;

    @Schema(description = "出生日期")
    private LocalDate birthday;

    @Schema(description = "身份证号")
    private String idCard;

    @Schema(description = "籍贯")
    private String nativePlace;

    @Schema(description = "婚姻状态 0-未婚 1-已婚 2-离婚 3-丧偶")
    private String maritalStatus;

    @Schema(description = "政治面貌")
    private String politicalStatus;

    @Schema(description = "学历")
    private String education;

    @Schema(description = "毕业院校")
    private String graduateSchool;

    @Schema(description = "专业")
    private String major;

    @Schema(description = "工号")
    private String no;

    @Schema(description = "部门ID")
    private Long departmentId;

    @Schema(description = "部门名称")
    private String departmentName;

    @Schema(description = "岗位名称")
    private String postName;

    @Schema(description = "岗位级别")
    private String postLevel;

    @Schema(description = "入职日期")
    private LocalDate entryDate;

    @Schema(description = "在职状态 0-离职 1-在职 2-停薪 3-离退 4-实习")
    private String onJobStatus;

    @Schema(description = "用户类型: 1-正式 2-临时 3-外包 4-外派")
    private String userType;

    @Schema(description = "合同类型")
    private String contractType;

    @Schema(description = "合同开始日期")
    private LocalDate contractStart;

    @Schema(description = "合同结束日期")
    private LocalDate contractEnd;

    @Schema(description = "薪资")
    private BigDecimal salary;

    @Schema(description = "头像URL")
    private String avatarUrl;

    @Schema(description = "状态: 1-正常 0-禁用")
    private String status;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    public EmployeeDTO() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public String getPersonnelName() { return personnelName; }
    public void setPersonnelName(String personnelName) { this.personnelName = personnelName; }

    public String getLoginName() { return loginName; }
    public void setLoginName(String loginName) { this.loginName = loginName; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getGender() { return gender; }
    public void setGender(String gender) { this.gender = gender; }

    public String getNation() { return nation; }
    public void setNation(String nation) { this.nation = nation; }

    public LocalDate getBirthday() { return birthday; }
    public void setBirthday(LocalDate birthday) { this.birthday = birthday; }

    public String getIdCard() { return idCard; }
    public void setIdCard(String idCard) { this.idCard = idCard; }

    public String getNativePlace() { return nativePlace; }
    public void setNativePlace(String nativePlace) { this.nativePlace = nativePlace; }

    public String getMaritalStatus() { return maritalStatus; }
    public void setMaritalStatus(String maritalStatus) { this.maritalStatus = maritalStatus; }

    public String getPoliticalStatus() { return politicalStatus; }
    public void setPoliticalStatus(String politicalStatus) { this.politicalStatus = politicalStatus; }

    public String getEducation() { return education; }
    public void setEducation(String education) { this.education = education; }

    public String getGraduateSchool() { return graduateSchool; }
    public void setGraduateSchool(String graduateSchool) { this.graduateSchool = graduateSchool; }

    public String getMajor() { return major; }
    public void setMajor(String major) { this.major = major; }

    public String getNo() { return no; }
    public void setNo(String no) { this.no = no; }

    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }

    public String getDepartmentName() { return departmentName; }
    public void setDepartmentName(String departmentName) { this.departmentName = departmentName; }

    public String getPostName() { return postName; }
    public void setPostName(String postName) { this.postName = postName; }

    public String getPostLevel() { return postLevel; }
    public void setPostLevel(String postLevel) { this.postLevel = postLevel; }

    public LocalDate getEntryDate() { return entryDate; }
    public void setEntryDate(LocalDate entryDate) { this.entryDate = entryDate; }

    public String getOnJobStatus() { return onJobStatus; }
    public void setOnJobStatus(String onJobStatus) { this.onJobStatus = onJobStatus; }

    public String getUserType() { return userType; }
    public void setUserType(String userType) { this.userType = userType; }

    public String getContractType() { return contractType; }
    public void setContractType(String contractType) { this.contractType = contractType; }

    public LocalDate getContractStart() { return contractStart; }
    public void setContractStart(LocalDate contractStart) { this.contractStart = contractStart; }

    public LocalDate getContractEnd() { return contractEnd; }
    public void setContractEnd(LocalDate contractEnd) { this.contractEnd = contractEnd; }

    public BigDecimal getSalary() { return salary; }
    public void setSalary(BigDecimal salary) { this.salary = salary; }

    public String getAvatarUrl() { return avatarUrl; }
    public void setAvatarUrl(String avatarUrl) { this.avatarUrl = avatarUrl; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
}