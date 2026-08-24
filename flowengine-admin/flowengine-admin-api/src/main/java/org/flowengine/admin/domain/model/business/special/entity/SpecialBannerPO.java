package org.flowengine.admin.domain.model.business.special.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 专题轮播图实体
 * 用于专题首页的轮播图管理
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("oa_special_banner")
public class SpecialBannerPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 轮播图标题 */
    private String title;

    /** 轮播图图片URL */
    private String imageUrl;

    /** 跳转链接 */
    private String linkUrl;

    /** 关联专题ID */
    private String specialId;

    /** 关联专题类型 */
    private String specialType;

    /** 排序号 */
    private Integer sortOrder;

    /** 显示位置: index-首页, detail-详情页 */
    private String position;

    /** 状态: 1-启用 0-禁用 */
    private String status;

    /** 跳转类型: none-无跳转, internal-内部链接, external-外部链接, special-专题 */
    private String linkType;

    /** 打开方式: _self-当前窗口, _blank-新窗口 */
    private String target;

    /** 开始时间 */
    private LocalDateTime startTime;

    /** 结束时间 */
    private LocalDateTime endTime;

    /** 备注 */
    private String remark;

    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private String delFlag;

    private String tenantCode;

    // ==================== 常量 ====================
    public static final String STATUS_ENABLED = "1";
    public static final String STATUS_DISABLED = "0";

    public static final String POSITION_INDEX = "index";
    public static final String POSITION_DETAIL = "detail";

    public static final String LINK_TYPE_NONE = "none";
    public static final String LINK_TYPE_INTERNAL = "internal";
    public static final String LINK_TYPE_EXTERNAL = "external";
    public static final String LINK_TYPE_SPECIAL = "special";

    public static final String TARGET_SELF = "_self";
    public static final String TARGET_BLANK = "_blank";
}
