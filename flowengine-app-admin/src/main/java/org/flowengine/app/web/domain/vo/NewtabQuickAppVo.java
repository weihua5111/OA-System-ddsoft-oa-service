package org.flowengine.app.web.domain.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 快捷应用VO
 * 20260515-陈伟华-快捷应用返回对象
 *
 * @author 陈伟华
 * @date 2026-05-15
 */
@Data
public class NewtabQuickAppVo implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    private Long id;

    /**
     * 应用ID
     */
    private Long appId;

    /**
     * 应用名称
     */
    private String appName;

    /**
     * 应用URL
     */
    private String appUrl;

    /**
     * 应用图标
     */
    private String appIcon;

    /**
     * 排序号
     */
    private Integer sortNo;

    /**
     * 来源:pc/mobile
     */
    private String source;
}
