package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 流程收藏持久化对象 - 对应 fe_wf_favorite 表
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@TableName("fe_wf_favorite")
public class WfFavoritePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 收藏ID */
    @TableField("favorite_id")
    private String favoriteId;

    /** 收藏类型: PROCESS_DEF-流程定义, PROCESS_INST-流程实例 */
    @TableField("favorite_type")
    private String favoriteType;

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

    /** 流程实例名称 */
    @TableField("inst_name")
    private String instName;

    /** 收藏用户ID */
    @TableField("user_id")
    private String userId;

    /** 收藏用户昵称 */
    @TableField("user_name")
    private String userName;

    /** 收藏夹名称 */
    @TableField("folder_name")
    private String folderName;

    /** 收藏状态: ACTIVE-有效, REMOVED-已移除 */
    @TableField("status")
    private String status;

    /** 收藏时间 */
    @TableField("favorite_time")
    private LocalDateTime favoriteTime;

    /** 移除时间 */
    @TableField("remove_time")
    private LocalDateTime removeTime;

    /** 创建时间 */
    @TableField("create_time")
    private LocalDateTime createTime;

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

    public String getFavoriteId() {
        return favoriteId;
    }

    public void setFavoriteId(String favoriteId) {
        this.favoriteId = favoriteId;
    }

    public String getFavoriteType() {
        return favoriteType;
    }

    public void setFavoriteType(String favoriteType) {
        this.favoriteType = favoriteType;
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

    public String getInstName() {
        return instName;
    }

    public void setInstName(String instName) {
        this.instName = instName;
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

    public String getFolderName() {
        return folderName;
    }

    public void setFolderName(String folderName) {
        this.folderName = folderName;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public LocalDateTime getFavoriteTime() {
        return favoriteTime;
    }

    public void setFavoriteTime(LocalDateTime favoriteTime) {
        this.favoriteTime = favoriteTime;
    }

    public LocalDateTime getRemoveTime() {
        return removeTime;
    }

    public void setRemoveTime(LocalDateTime removeTime) {
        this.removeTime = removeTime;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    public void setDelFlag(int delFlag) {
        this.delFlag = delFlag;
    }
}
