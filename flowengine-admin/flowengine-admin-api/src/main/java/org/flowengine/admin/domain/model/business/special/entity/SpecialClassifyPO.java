package org.flowengine.admin.domain.model.business.special.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 专题分类实体
 * 用于专题的分类管理，如：推荐、最新、热门等
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("oa_special_classify")
public class SpecialClassifyPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 分类名称 */
    private String name;

    /** 分类编码 */
    private String code;

    /** 分类图标 */
    private String icon;

    /** 分类描述 */
    private String description;

    /** 排序号 */
    private Integer sortOrder;

    /** 状态: 1-启用 0-禁用 */
    private String status;

    /** 专题类型: service-服务专题, work-办事专题, app-应用专题 */
    private String specialType;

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

    public static final String SPECIAL_TYPE_SERVICE = "service";
    public static final String SPECIAL_TYPE_WORK = "work";
    public static final String SPECIAL_TYPE_APP = "app";

    // 默认分类编码
    public static final String CODE_RECOMMEND = "recommend";
    public static final String CODE_LATEST = "latest";
    public static final String CODE_HOT = "hot";
}
