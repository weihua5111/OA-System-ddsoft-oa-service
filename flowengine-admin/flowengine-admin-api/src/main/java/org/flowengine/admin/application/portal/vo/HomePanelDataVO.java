package org.flowengine.admin.application.portal.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * 首页面板数据VO
 */
@Data
public class HomePanelDataVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 布局信息 */
    private PortalLayoutVO layout;

    /** 面板列表 */
    private List<PanelItemVO> panels;

    /** 面板数据聚合 */
    private Map<String, Object> panelData;

    /** 待办统计 */
    private TodoStatisticsVO todoStatistics;

    /** 流程统计 */
    private FlowStatisticsVO flowStatistics;

    /** 项目概览 */
    private ProjectOverviewVO projectOverview;
}
