package org.flowengine.admin.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

/**
 * 用户详情DTO
 */
@Schema(description = "用户详情")
public class SysUserDetailDTO {

    @Schema(description = "用户ID")
    private Long userId;

    @Schema(description = "用户名称")
    private String userName;

    @Schema(description = "用户昵称")
    private String nickName;

    @Schema(description = "用户类型")
    private String userType;

    @Schema(description = "部门ID")
    private Long deptId;

    @Schema(description = "部门名称")
    private String deptName;

    @Schema(description = "公司ID")
    private Long companyId;

    @Schema(description = "公司名称")
    private String companyName;

    @Schema(description = "邮箱")
    private String email;

    @Schema(description = "手机号码")
    private String phonenumber;

    @Schema(description = "用户性别:0=未知,1=男性,2=女性")
    private String sex;

    @Schema(description = "用户头像")
    private String avatar;

    @Schema(description = "状态:normal=正常,hidden=停用")
    private String status;

    @Schema(description = "工号")
    private String no;

    @Schema(description = "手机号")
    private String phone;

    @Schema(description = "部门负责人ID")
    private Long leaderId;

    @Schema(description = "部门负责人姓名")
    private String leaderName;

    @Schema(description = "身份证号")
    private String idCard;

    @Schema(description = "入职日期")
    private String entryDate;

    @Schema(description = "出生日期")
    private String birthday;

    @Schema(description = "籍贯")
    private String nativePlace;

    @Schema(description = "家庭住址")
    private String address;

    @Schema(description = "微信号")
    private String wechatId;

    @Schema(description = "QQ号")
    private String qqId;

    @Schema(description = "紧急联系人")
    private String emergencyContact;

    @Schema(description = "紧急联系电话")
    private String emergencyPhone;

    @Schema(description = "岗位ID")
    private Long postId;

    @Schema(description = "岗位名称")
    private String postName;

    @Schema(description = "签名图片")
    private String signatureUrl;

    @Schema(description = "排序号")
    private Integer sortNum;

    @Schema(description = "最后登录IP")
    private String loginIp;

    @Schema(description = "最后登录时间")
    private LocalDateTime loginDate;

    @Schema(description = "角色列表")
    private Object roleList;

    @Schema(description = "备注信息")
    private String remark;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;

    public SysUserDetailDTO() {}

    // Getter methods
    public Long getUserId() { return userId; }
    public String getUserName() { return userName; }
    public String getNickName() { return nickName; }
    public String getUserType() { return userType; }
    public Long getDeptId() { return deptId; }
    public String getDeptName() { return deptName; }
    public Long getCompanyId() { return companyId; }
    public String getCompanyName() { return companyName; }
    public String getEmail() { return email; }
    public String getPhonenumber() { return phonenumber; }
    public String getSex() { return sex; }
    public String getAvatar() { return avatar; }
    public String getStatus() { return status; }
    public String getNo() { return no; }
    public String getPhone() { return phone; }
    public Long getLeaderId() { return leaderId; }
    public String getLeaderName() { return leaderName; }
    public String getIdCard() { return idCard; }
    public String getEntryDate() { return entryDate; }
    public String getBirthday() { return birthday; }
    public String getNativePlace() { return nativePlace; }
    public String getAddress() { return address; }
    public String getWechatId() { return wechatId; }
    public String getQqId() { return qqId; }
    public String getEmergencyContact() { return emergencyContact; }
    public String getEmergencyPhone() { return emergencyPhone; }
    public Long getPostId() { return postId; }
    public String getPostName() { return postName; }
    public String getSignatureUrl() { return signatureUrl; }
    public Integer getSortNum() { return sortNum; }
    public String getLoginIp() { return loginIp; }
    public LocalDateTime getLoginDate() { return loginDate; }
    public Object getRoleList() { return roleList; }
    public String getRemark() { return remark; }
    public LocalDateTime getCreateTime() { return createTime; }
    public LocalDateTime getUpdateTime() { return updateTime; }

    // Setter methods
    public void setUserId(Long userId) { this.userId = userId; }
    public void setUserName(String userName) { this.userName = userName; }
    public void setNickName(String nickName) { this.nickName = nickName; }
    public void setUserType(String userType) { this.userType = userType; }
    public void setDeptId(Long deptId) { this.deptId = deptId; }
    public void setDeptName(String deptName) { this.deptName = deptName; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public void setCompanyName(String companyName) { this.companyName = companyName; }
    public void setEmail(String email) { this.email = email; }
    public void setPhonenumber(String phonenumber) { this.phonenumber = phonenumber; }
    public void setSex(String sex) { this.sex = sex; }
    public void setAvatar(String avatar) { this.avatar = avatar; }
    public void setStatus(String status) { this.status = status; }
    public void setNo(String no) { this.no = no; }
    public void setPhone(String phone) { this.phone = phone; }
    public void setLeaderId(Long leaderId) { this.leaderId = leaderId; }
    public void setLeaderName(String leaderName) { this.leaderName = leaderName; }
    public void setIdCard(String idCard) { this.idCard = idCard; }
    public void setEntryDate(String entryDate) { this.entryDate = entryDate; }
    public void setBirthday(String birthday) { this.birthday = birthday; }
    public void setNativePlace(String nativePlace) { this.nativePlace = nativePlace; }
    public void setAddress(String address) { this.address = address; }
    public void setWechatId(String wechatId) { this.wechatId = wechatId; }
    public void setQqId(String qqId) { this.qqId = qqId; }
    public void setEmergencyContact(String emergencyContact) { this.emergencyContact = emergencyContact; }
    public void setEmergencyPhone(String emergencyPhone) { this.emergencyPhone = emergencyPhone; }
    public void setPostId(Long postId) { this.postId = postId; }
    public void setPostName(String postName) { this.postName = postName; }
    public void setSignatureUrl(String signatureUrl) { this.signatureUrl = signatureUrl; }
    public void setSortNum(Integer sortNum) { this.sortNum = sortNum; }
    public void setLoginIp(String loginIp) { this.loginIp = loginIp; }
    public void setLoginDate(LocalDateTime loginDate) { this.loginDate = loginDate; }
    public void setRoleList(Object roleList) { this.roleList = roleList; }
    public void setRemark(String remark) { this.remark = remark; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
}
