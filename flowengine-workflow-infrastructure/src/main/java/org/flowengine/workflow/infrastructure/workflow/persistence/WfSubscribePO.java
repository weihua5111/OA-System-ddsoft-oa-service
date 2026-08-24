package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 流程订阅持久化对象 - 对应 fe_wf_subscribe 表
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@TableName("fe_wf_subscribe")
public class WfSubscribePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 订阅ID */
    @TableField("subscribe_id")
    private String subscribeId;

    /** 订阅类型: PROCESS_DEF-按流程定义, PROCESS_INST-按流程实例 */
    @TableField("subscribe_type")
    private String subscribeType;

    /** 流程定义Key */
    @TableField("proc_key")
    private String procKey;

    /** 流程定义ID */
    @TableField("proc_id")
    private String procId;

    /** 流程定义名称 */
    @TableField("proc_name")
    private String procName;

    /** 流程实例ID */
    @TableField("inst_id")
    private String instId;

    /** 订阅用户ID */
    @TableField("user_id")
    private String userId;

    /** 订阅用户昵称 */
    @TableField("user_name")
    private String userName;

    /** 订阅状态: ACTIVE-有效, INACTIVE-已取消 */
    @TableField("status")
    private String status;

    /** 通知方式: IN_APP-站内信, SMS-短信, EMAIL-邮件, ALL-全部 */
    @TableField("notify_types")
    private String notifyTypes;

    /** 订阅时间 */
    @TableField("subscribe_time")
    private LocalDateTime subscribeTime;

    /** 取消时间 */
    @TableField("unsubscribe_time")
    private LocalDateTime unsubscribeTime;

    /** 创建时间 */
    @TableField("create_time")
    private LocalDateTime createTime;

    /** 更新时间 */
    @TableField("update_time")
    private LocalDateTime updateTime;

    /** 租户ID */
    @TableField("tenant_id")
    private Long tenantId;

    /** 删除标志: 0-正常, 1-已删除 */
    @TableField("del_flag")
    private Integer delFlag;

    // ==================== 兼容oa-jees…系统的方法 ====================

    /** 兼容oa-jees…系统 */
    public String getLoginName() {
        return this.userId;
    }

    /** 兼容oa-jees…系统 */
    public void setLoginName(String loginName) {
        this.userId = loginName;
    }

    public String getSubscribeId() {
        return subscribeId;
    }

    public void setSubscribeId(String subscribeId) {
        this.subscribeId = subscribeId;
    }

    public String getSubscribeType() {
        return subscribeType;
    }

    public void setSubscribeType(String subscribeType) {
        this.subscribeType = subscribeType;
    }

    public String getProcKey() {
        return procKey;
    }

    public void setProcKey(String procKey) {
        this.procKey = procKey;
    }

    public String getProcId() {
        return procId;
    }

    public void setProcId(String procId) {
        this.procId = procId;
    }

    public String getProcName() {
        return procName;
    }

    public void setProcName(String procName) {
        this.procName = procName;
    }

    public String getInstId() {
        return instId;
    }

    public void setInstId(String instId) {
        this.instId = instId;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getUserName() {
        return userName;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getNotifyTypes() {
        return notifyTypes;
    }

    public void setNotifyTypes(String notifyTypes) {
        this.notifyTypes = notifyTypes;
    }

    public LocalDateTime getSubscribeTime() {
        return subscribeTime;
    }

    public void setSubscribeTime(LocalDateTime subscribeTime) {
        this.subscribeTime = subscribeTime;
    }

    public LocalDateTime getUnsubscribeTime() {
        return unsubscribeTime;
    }

    public void setUnsubscribeTime(LocalDateTime unsubscribeTime) {
        this.unsubscribeTime = unsubscribeTime;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    public LocalDateTime getUpdateTime() {
        return updateTime;
    }

    public void setUpdateTime(LocalDateTime updateTime) {
        this.updateTime = updateTime;
    }

    public void setDelFlag(int delFlag) {
        this.delFlag = delFlag;
    }
}
