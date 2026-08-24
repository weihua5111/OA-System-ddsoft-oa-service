package org.flowengine.admin.domain.model.business.service.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 服务专题实体
 * 对应前端 ServiceSpecialDTO
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("oa_service_special")
public class ServiceSpecialPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 专题名称 */
    private String comprehensiveName;

    /** 栏目ID */
    private String comprehensiveColumnId;

    /** 栏目名称 */
    private String comprehensiveColumnName;

    /** 类型ID */
    private String comprehensiveType;

    /** 类型名称 */
    private String comprehensiveTypeName;

    /** 封面图片 */
    private String comprehensiveImage;

    /** 是否显示右侧区域: 0-否 1-是 */
    private String showRight;

    /** 头部标题 */
    private String headTitle;

    /** 标题颜色 */
    private String headColor;

    /** 应用详情宽度(%) */
    private String headWidth;

    /** 应用详情高度(px) */
    private String headHeight;

    /** 头部图片 */
    private String headImage;

    /** 头部内容 */
    private String headContent;

    /** 头部设置(JSON) */
    private String headType;

    /** 头部背景类型: 0-颜色 1-图片 */
    private String headBackgroundType;

    /** 头部渐变色配置(JSON) */
    private String headGradient;

    /** 中间Tab设置(JSON) */
    private String tabType;

    /** 右区设置(JSON) */
    private String rightType;

    /** 背景类型: 0-颜色 1-图片 */
    private String backgroundType;

    /** 背景渐变色配置(JSON) */
    private String gradient;

    /** 授权用户列表(JSON) */
    private String userList;

    /** 授权部门列表(JSON) */
    private String deptList;

    /** 授权角色列表(JSON) */
    private String roleList;

    /** 路由URL */
    private String router;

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
    public static final String SHOW_RIGHT_NO = "0";
    public static final String SHOW_RIGHT_YES = "1";
    public static final String BACKGROUND_TYPE_COLOR = "0";
    public static final String BACKGROUND_TYPE_IMAGE = "1";
}
