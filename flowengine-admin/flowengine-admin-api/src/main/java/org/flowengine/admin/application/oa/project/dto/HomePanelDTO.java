package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 首页面板DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class HomePanelDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 面板ID */
    private String panelId;

    /** 面板名称 */
    private String panelName;

    /** 面板数据项列表 */
    private List<PanelItemDTO> panelData;
}
