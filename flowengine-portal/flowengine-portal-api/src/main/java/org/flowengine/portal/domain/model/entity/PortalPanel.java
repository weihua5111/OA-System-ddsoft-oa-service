package org.flowengine.portal.domain.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 门户面板配置实体
 * 定义系统可用的面板组件
 */
@Data
@Accessors(chain = true)
@TableName("sys_portal_panel")
public class PortalPanel implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.INPUT)
    private String id;

    /**
     * 面板编码（唯一标识）
     */
    private String panelCode;

    /**
     * 面板名称
     */
    private String panelName;

    /**
     * 面板类型：card-卡片、chart-图表、list-列表、form-表单、iframe-嵌入页
     */
    private String panelType;

    /**
     * 面板分类：system-系统、business-业务、tool-工具、info-信息
     */
    private String category;

    /**
     * 面板图标
     */
    private String icon;

    /**
     * 面板描述
     */
    private String description;

    /**
     * 面板配置JSON（默认配置）
     */
    private String configJson;

    /**
     * 面板数据接口
     */
    private String dataApi;

    /**
     * 面板组件路径（前端组件路径）
     */
    private String componentPath;

    /**
     * 排序号
     */
    @TableField("sort_no")
    private Integer sortNo;

    /**
     * 是否启用：0-禁用，1-启用
     */
    private String status;

    /**
     * 是否支持用户自定义：0-不支持，1-支持
     */
    @TableField("user_configurable")
    private String userConfigurable;

    /**
     * 默认宽度（grid列数）
     */
    @TableField("default_span")
    private Integer defaultSpan;

    /**
     * 默认高度（像素）
     */
    @TableField("default_height")
    private Integer defaultHeight;

    /**
     * 租户编码
     */
    private String tenantCode;

    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;

    @TableLogic(value = "0", delval = "1")
    private String delFlag;
}
