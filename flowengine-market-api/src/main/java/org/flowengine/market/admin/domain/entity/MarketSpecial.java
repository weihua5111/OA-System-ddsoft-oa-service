package org.flowengine.market.admin.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 专题实体
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("market_special")
public class MarketSpecial implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 专题名称 */
    private String name;

    /** 标题 */
    private String title;

    /** 副标题 */
    private String subTitle;

    /** 图标URL */
    private String iconUrl;

    /** 封面图 */
    private String coverImage;

    /** 路由URL */
    private String routeUrl;

    /** 描述 */
    private String description;

    /** 内容 */
    private String content;

    /** 排序 */
    private Integer sortOrder;

    /** 状态: 0-停用 1-启用 */
    private String status;

    /** 浏览数 */
    private Integer viewCount;

    /** 点赞数 */
    private Integer likeCount;

    /** 是否启用权限: 0-否 1-是 */
    private String enableAuth;

    /** 权限部门ID列表(逗号分隔) */
    private String authDeptIds;

    /** 权限用户ID列表(逗号分隔) */
    private String authUserIds;

    /** 创建者 */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新者 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志: 0-正常 1-删除 */
    @TableLogic
    private Integer delFlag;

    /** 租户编码 */
    private String tenantCode;
}
