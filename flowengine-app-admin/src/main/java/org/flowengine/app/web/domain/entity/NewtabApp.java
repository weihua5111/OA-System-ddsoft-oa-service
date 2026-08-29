package org.flowengine.app.web.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;

import java.io.Serializable;
import java.util.Date;

/**
 * 新标签页应用表 newtab_app
 *
 * @author 陈伟华
 * @date 2026-05-04
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("newtab_app")
public class NewtabApp extends BaseEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * create_by/create_dept/update_by 字段在 BaseEntity 中存在，
     * 但数据库表使用 create_user 列名，故标记为非数据库字段。
     */
    @TableField(exist = false)
    private Long createBy;

    @TableField(exist = false)
    private Long createDept;

    @TableField(exist = false)
    private Long updateBy;

    /**
     * 应用名称
     */
    private String name;

    /**
     * 应用URL
     */
    private String url;

    /**
     * 应用图标
     */
    private String icon;

    /**
     * 图标类型:emoji/favicon/upload
     */
    private String iconType;

    /**
     * 版本号
     */
    private String version;

    /**
     * 评分 0-5
     */
    private java.math.BigDecimal rating;

    /**
     * 下载量
     */
    private String downloads;

    /**
     * 标签(JSON数组)
     */
    private String tags;

    /**
     * 所属专题ID
     */
    private Long topicId;

    /**
     * 所属分类ID
     */
    private Long categoryId;

    /**
     * 应用描述
     */
    private String description;

    /**
     * 应用截图(JSON数组)
     */
    private String screenshots;

    /**
     * 可见用户(JSON数组)
     */
    private String effectiveUser;

    /**
     * 可见部门(JSON数组)
     */
    private String effectiveDept;

    /**
     * 可见角色(JSON数组)
     */
    private String effectiveRole;

    /**
     * 状态:0-停用 1-启用
     */
    private Integer status;

    /**
     * 删除标志:0-正常 1-已删除
     */
    @TableLogic
    private Integer delFlag;

    /**
     * 备注
     */
    private String remark;

}
