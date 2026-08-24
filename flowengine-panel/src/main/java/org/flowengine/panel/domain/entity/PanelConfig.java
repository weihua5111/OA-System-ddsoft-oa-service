package org.flowengine.panel.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 面板配置实体
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("panel_config")
public class PanelConfig implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 配置名称 */
    private String configName;

    /** 唯一编码 */
    private String configCode;

    /** 配置类型: 1-工作台 2-首页 3-仪表盘 */
    private Integer configType;

    /** 布局类型: grid/flex/absolute */
    private String layoutType;

    /** 面板JSON配置(拖拽布局数据) */
    private String configJson;

    /** 列数 */
    private Integer columns;

    /** 是否默认: 0-否 1-是 */
    private Integer defaultFlag;

    /** 所属用户ID(null表示公共配置) */
    private Long userId;

    /** 状态: 1-启用 2-禁用 */
    private Integer status;

    /** 描述 */
    private String description;

    /** 排序 */
    private Integer sort;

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
}
