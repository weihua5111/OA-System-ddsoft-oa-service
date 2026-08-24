package org.flowengine.app.web.domain.bo;

import lombok.Data;

/**
 * 悬浮窗配置BO
 */
@Data
public class SystemFloatConfigBo {
    private Long id;
    private String name;
    private String effectiveUser;
    private String effectiveDepartment;
    private String effectiveRole;
    private Integer enabled;
    private Integer floatEnabled;
    private Integer allowDrag;
    private Integer allowDrag2;
    private Integer showText;
    private String floatBgColor;
    private String fontSize;
    private String borderRadius;
    private String floatWidth;
    private Integer customFloatApp;
    private Object customFloatApps;
    private Integer pageNum;
    private Integer pageSize;
}
