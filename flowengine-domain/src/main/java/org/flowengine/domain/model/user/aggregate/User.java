package org.flowengine.domain.model.user.aggregate;

import lombok.Builder;
import lombok.Getter;
import lombok.Setter;
import org.flowengine.domain.AggregateRoot;
import org.flowengine.domain.event.DomainEvent;
import org.flowengine.domain.model.user.value.UserGender;
import org.flowengine.domain.model.user.value.UserStatus;

import java.time.LocalDateTime;

/**
 * 用户聚合根
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
@Getter
@Setter
public class User extends AggregateRoot<User> {

    private String tenantId;
    private Long deptId;
    private String userName;
    private String nickName;
    private String userType;
    private String email;
    private String phonenumber;
    private String avatar;
    private String password;
    private String loginIp;
    private LocalDateTime loginDate;
    private String remark;
    private UserGender gender;
    private UserStatus status;
    private Boolean deleted;

    public User() {}

    @Builder
    public User(Long id, LocalDateTime createTime, String createBy,
            LocalDateTime updateTime, String updateBy, Long version,
            Boolean deleted, String tenantId, Long deptId, String userName,
            String nickName, String userType, String email, String phonenumber,
            String avatar, String password, String loginIp, LocalDateTime loginDate,
            String remark, UserGender gender, UserStatus status) {
        this.id = id;
        this.createTime = createTime;
        this.createBy = createBy;
        this.updateTime = updateTime;
        this.updateBy = updateBy;
        this.version = version;
        this.deleted = deleted;
        this.tenantId = tenantId;
        this.deptId = deptId;
        this.userName = userName;
        this.nickName = nickName;
        this.userType = userType;
        this.email = email;
        this.phonenumber = phonenumber;
        this.avatar = avatar;
        this.password = password;
        this.loginIp = loginIp;
        this.loginDate = loginDate;
        this.remark = remark;
        this.gender = gender;
        this.status = status;
    }

    @Override
    public void applyEvent(DomainEvent event) {
        // 事件重放逻辑
    }

    @Override
    protected Class<User> getType() {
        return User.class;
    }

    public boolean hasEmail() {
        return email != null && !email.isEmpty();
    }

    // ==================== 状态变更行为 ====================

    /**
     * 激活用户
     *
     * @param operator 操作人
     */
    public void activate(String operator) {
        if (this.status == UserStatus.DISABLED) {
            this.status = UserStatus.NORMAL;
            this.updateAggregate(operator);
        }
    }

    /**
     * 停用用户
     *
     * @param operator 操作人
     */
    public void deactivate(String operator) {
        if (this.status == UserStatus.NORMAL) {
            this.status = UserStatus.DISABLED;
            this.updateAggregate(operator);
        }
    }

    /**
     * 变更邮箱
     *
     * @param newEmail 新邮箱地址
     * @param operator 操作人
     */
    public void changeEmail(String newEmail, String operator) {
        if (newEmail == null || newEmail.isBlank()) {
            throw new IllegalArgumentException("邮箱地址不能为空");
        }
        this.email = newEmail;
        this.updateAggregate(operator);
    }

    /**
     * 变更手机号
     *
     * @param newPhone 新手机号
     * @param operator 操作人
     */
    public void changePhonenumber(String newPhone, String operator) {
        this.phonenumber = newPhone;
        this.updateAggregate(operator);
    }

    /**
     * 更新登录信息
     *
     * @param loginIp 登录IP
     * @param loginDate 登录时间
     */
    public void recordLogin(String loginIp, LocalDateTime loginDate) {
        this.loginIp = loginIp;
        this.loginDate = loginDate;
    }

    /**
     * 判断用户是否已激活
     */
    public boolean isActive() {
        return this.status == UserStatus.NORMAL;
    }

    /**
     * 判断用户是否可用（isActive 别名，供 UserSelectorService 使用）
     */
    public boolean isAvailable() {
        return isActive();
    }

    // 显式 getter/setter（JDK 25 + proc=full 兼容）
    public String getTenantId() { return tenantId; }
    public void setTenantId(String tenantId) { this.tenantId = tenantId; }
    public Long getDeptId() { return deptId; }
    public void setDeptId(Long deptId) { this.deptId = deptId; }
    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }
    public String getNickName() { return nickName; }
    public void setNickName(String nickName) { this.nickName = nickName; }
    public String getUserType() { return userType; }
    public void setUserType(String userType) { this.userType = userType; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPhonenumber() { return phonenumber; }
    public void setPhonenumber(String phonenumber) { this.phonenumber = phonenumber; }
    public String getAvatar() { return avatar; }
    public void setAvatar(String avatar) { this.avatar = avatar; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public String getLoginIp() { return loginIp; }
    public void setLoginIp(String loginIp) { this.loginIp = loginIp; }
    public LocalDateTime getLoginDate() { return loginDate; }
    public void setLoginDate(LocalDateTime loginDate) { this.loginDate = loginDate; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public UserGender getGender() { return gender; }
    public void setGender(UserGender gender) { this.gender = gender; }
    public UserStatus getStatus() { return status; }
    public void setStatus(UserStatus status) { this.status = status; }
    public Boolean getDeleted() { return deleted; }
    public void setDeleted(Boolean deleted) { this.deleted = deleted; }
}
