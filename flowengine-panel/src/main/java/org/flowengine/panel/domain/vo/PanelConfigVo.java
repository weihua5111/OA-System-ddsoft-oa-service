package org.flowengine.panel.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 面板配置视图对象
 *
 * @author 陈伟华
 */
@Data
public class PanelConfigVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    private String id;

    /** 配置名称 */
    private String configName;

    /** 唯一编码 */
    private String configCode;

    /** 配置类型: 1-工作台 2-首页 3-仪表盘 */
    private Integer configType;

    /** 配置类型文字 */
    private String configTypeName;

    /** 布局类型: grid/flex/absolute */
    private String layoutType;

    /** 面板JSON配置 */
    private String configJson;

    /** 列数 */
    private Integer columns;

    /** 是否默认: 0-否 1-是 */
    private Integer defaultFlag;

    /** 所属用户ID */
    private Long userId;

    /** 状态: 1-启用 2-禁用 */
    private Integer status;

    /** 状态文字 */
    private String statusName;

    /** 描述 */
    private String description;

    /** 排序 */
    private Integer sort;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
