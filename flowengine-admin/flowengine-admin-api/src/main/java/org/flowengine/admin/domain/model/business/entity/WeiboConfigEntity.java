package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 微博默认关注配置实体
 * 存储微博默认关注/被关注权限配置
 *
 * @author ChenWeihua
 */
@Data
@Accessors(chain = true)
@TableName("sys_weibo_config")
public class WeiboConfigEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 配置类型：follow-默认关注，fans-默认粉丝
     */
    private String configType;

    /**
     * 微博用户ID
     */
    private String weiboUserId;

    /**
     * 微博用户名
     */
    private String weiboUserName;

    /**
     * 微博头像
     */
    private String weiboAvatar;

    /**
     * 权限类型：public-公开，private-私密
     */
    private String permissionType;

    /**
     * 是否启用：0-禁用，1-启用
     */
    private String enabled;

    /**
     * 备注
     */
    private String remark;

    /**
     * 排序
     */
    private Integer sort;

    /**
     * 状态：0-禁用，1-启用
     */
    private String status;

    /**
     * 租户ID
     */
    private Long tenantId;

    /**
     * 创建者
     */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /**
     * 更新者
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /**
     * 更新时间
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /**
     * 删除标志：0-未删除，1-已删除
     */
    @TableLogic
    private String delFlag;

    /**
     * 乐观锁版本
     */
    @Version
    private Integer version;
}

