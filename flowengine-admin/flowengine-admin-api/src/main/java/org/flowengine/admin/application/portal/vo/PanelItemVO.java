package org.flowengine.admin.application.portal.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 面板项VO
 */
@Data
public class PanelItemVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 实例ID */
    private String instanceId;

    /** 面板ID */
    private String panelId;

    /** 面板编码 */
    private String panelCode;

    /** 面板名称 */
    private String panelName;

    /** 组件路径 */
    private String componentPath;

    /** 配置JSON */
    private String configJson;

    /** 数据API */
    private String dataApi;

    /** 宽度 */
    private Integer span;

    /** 高度 */
    private Integer height;

    /** X坐标 */
    private Integer x;

    /** Y坐标 */
    private Integer y;

    /** 排序 */
    private Integer sort;

    /** 是否折叠 */
    private Boolean collapsed;
}
