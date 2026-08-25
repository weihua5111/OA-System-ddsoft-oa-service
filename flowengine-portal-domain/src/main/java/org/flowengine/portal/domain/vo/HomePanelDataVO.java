package org.flowengine.portal.domain.vo;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * 首页面板数据VO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class HomePanelDataVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private PortalUserLayoutVO layout;
    private List<PanelItemVO> panels;
    private Map<String, Object> panelData;
}
