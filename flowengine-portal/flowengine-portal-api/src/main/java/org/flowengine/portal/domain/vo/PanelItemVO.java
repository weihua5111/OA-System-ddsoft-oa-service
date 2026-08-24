package org.flowengine.portal.domain.vo;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.io.Serial;
import java.io.Serializable;

/**
 * 面板项配置VO
 * 描述用户布局中的单个面板配置
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PanelItemVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String instanceId;
    private String panelId;
    private String panelCode;
    private String panelName;
    private String componentPath;
    private String configJson;
    private String dataApi;
    private Integer span;
    private Integer height;
    private Integer x;
    private Integer y;
    private Integer sort;
    private Boolean collapsed;
    private Boolean refreshing;
}
