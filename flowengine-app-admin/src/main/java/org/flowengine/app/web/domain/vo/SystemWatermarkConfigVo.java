package org.flowengine.app.web.domain.vo;

import lombok.Data;

/**
 * 水印配置VO
 */
@Data
public class SystemWatermarkConfigVo {
    private Long id;
    private String name;
    private String configKey;
    private String effectiveUser;
    private String effectiveDepartment;
    private String effectiveRole;
    private Integer enabled;
    private Integer isDefault;
    private Object content;
    private String fontColor;
    private Integer fontSize;
    private String fontWeight;
    private String fontFamily;
    private Integer zIndex;
    private Double rotate;
    private Integer gapX;
    private Integer gapY;
    private Integer offsetX;
    private Integer offsetY;
    private Integer width;
    private Integer height;
    private String createTime;
    private String updateTime;
}
