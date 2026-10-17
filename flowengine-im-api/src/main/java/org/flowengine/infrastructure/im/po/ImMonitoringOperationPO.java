package org.flowengine.infrastructure.im.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * IM监控操作 PO
 * 用于记录用户之间的监控关系
 *
 * @author 陈伟华
 */
@TableName("im_monitoring_operation")
public class ImMonitoringOperationPO {

    @TableId(value = "id", type = IdType.ASSIGN_UUID)
    private String id;

    private String userId;

    private String targetUserId;

    private String targetUserName;

    private String targetUserAvatar;

    private String status;

    private LocalDateTime createTime;

    private LocalDateTime expireTime;

    private String remark;

    /**
     * 租户编号。
     * <p>
     * 20261017-chenweihua：与 ImGroupMember / ImUserPublicKeyPO 同口径。
     * im_monitoring_operation.tenant_id 是 NOT NULL DEFAULT '000000'，
     * 而本表不在 tenant.strict-tables 清单里 —— 无登录态场景下租户拦截器直接放行不补列，
     * 监控关系会落进默认租户，而租户用户按真实租户查 selectByUserId 就查不到，
     * 表现为「刚添加的监控关系读不出来」。
     */
    private String tenantId;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getTargetUserId() {
        return targetUserId;
    }

    public void setTargetUserId(String targetUserId) {
        this.targetUserId = targetUserId;
    }

    public String getTargetUserName() {
        return targetUserName;
    }

    public void setTargetUserName(String targetUserName) {
        this.targetUserName = targetUserName;
    }

    public String getTargetUserAvatar() {
        return targetUserAvatar;
    }

    public void setTargetUserAvatar(String targetUserAvatar) {
        this.targetUserAvatar = targetUserAvatar;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    public LocalDateTime getExpireTime() {
        return expireTime;
    }

    public void setExpireTime(LocalDateTime expireTime) {
        this.expireTime = expireTime;
    }

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }
}
