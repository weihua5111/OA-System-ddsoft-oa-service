package org.flowengine.portal.application.portal.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.portal.domain.dto.PortalPanelSaveDTO;
import org.flowengine.portal.domain.model.entity.PortalPanel;
import org.flowengine.portal.domain.vo.PortalPanelVO;
import org.flowengine.portal.infrastructure.portal.mapper.PortalPanelMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * 面板配置应用服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PortalPanelApplicationService {

    private final PortalPanelMapper panelMapper;

    /**
     * 查询所有启用的面板
     */
    public List<PortalPanelVO> listEnabled() {
        LambdaQueryWrapper<PortalPanel> w = Wrappers.lambdaQuery();
        w.eq(PortalPanel::getDelFlag, "0")
         .eq(PortalPanel::getStatus, "1")
         .orderByAsc(PortalPanel::getSortNo);
        List<PortalPanel> panels = panelMapper.selectList(w);
        return convertToVO(panels);
    }

    /**
     * 查询所有面板（包含禁用的）
     */
    public List<PortalPanelVO> listAll() {
        LambdaQueryWrapper<PortalPanel> w = Wrappers.lambdaQuery();
        w.eq(PortalPanel::getDelFlag, "0")
         .orderByAsc(PortalPanel::getSortNo);
        List<PortalPanel> panels = panelMapper.selectList(w);
        return convertToVO(panels);
    }

    /**
     * 根据分类查询面板
     */
    public List<PortalPanelVO> listByCategory(String category) {
        LambdaQueryWrapper<PortalPanel> w = Wrappers.lambdaQuery();
        w.eq(PortalPanel::getDelFlag, "0")
         .eq(PortalPanel::getStatus, "1")
         .eq(category != null, PortalPanel::getCategory, category)
         .orderByAsc(PortalPanel::getSortNo);
        List<PortalPanel> panels = panelMapper.selectList(w);
        return convertToVO(panels);
    }

    /**
     * 根据编码查询面板
     */
    public PortalPanelVO getByCode(String panelCode) {
        LambdaQueryWrapper<PortalPanel> w = Wrappers.lambdaQuery();
        w.eq(PortalPanel::getDelFlag, "0")
         .eq(PortalPanel::getPanelCode, panelCode);
        PortalPanel panel = panelMapper.selectOne(w);
        return panel != null ? convertToVO(panel) : null;
    }

    /**
     * 根据ID查询
     */
    public PortalPanelVO getById(String id) {
        PortalPanel panel = panelMapper.selectById(id);
        return panel != null ? convertToVO(panel) : null;
    }

    /**
     * 保存面板
     */
    @Transactional(rollbackFor = Exception.class)
    public void save(PortalPanelSaveDTO dto) {
        PortalPanel panel = new PortalPanel();
        panel.setId(dto.getId());
        panel.setPanelCode(dto.getPanelCode());
        panel.setPanelName(dto.getPanelName());
        panel.setPanelType(dto.getPanelType());
        panel.setCategory(dto.getCategory());
        panel.setIcon(dto.getIcon());
        panel.setDescription(dto.getDescription());
        panel.setConfigJson(dto.getConfigJson());
        panel.setDataApi(dto.getDataApi());
        panel.setComponentPath(dto.getComponentPath());
        panel.setSortNo(dto.getSortNo());
        panel.setStatus(dto.getStatus());
        panel.setUserConfigurable(dto.getUserConfigurable());
        panel.setDefaultSpan(dto.getDefaultSpan());
        panel.setDefaultHeight(dto.getDefaultHeight());
        panel.setDelFlag("0");

        if (panel.getId() == null || panel.getId().isEmpty()) {
            panelMapper.insert(panel);
        } else {
            panelMapper.updateById(panel);
        }
    }

    /**
     * 删除面板
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(String id) {
        panelMapper.deleteById(id);
    }

    /**
     * 更新状态
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(String id, String status) {
        PortalPanel panel = panelMapper.selectById(id);
        if (panel != null) {
            panel.setStatus(status);
            panelMapper.updateById(panel);
        }
    }

    /**
     * 初始化默认面板
     */
    @Transactional(rollbackFor = Exception.class)
    public void initDefaultPanels() {
        LambdaQueryWrapper<PortalPanel> w = Wrappers.lambdaQuery();
        w.eq(PortalPanel::getDelFlag, "0");
        long count = panelMapper.selectCount(w);

        if (count == 0) {
            List<PortalPanel> defaultPanels = createDefaultPanels();
            for (PortalPanel panel : defaultPanels) {
                panelMapper.insert(panel);
            }
            log.info("Initialized {} default portal panels", defaultPanels.size());
        }
    }

    private List<PortalPanel> createDefaultPanels() {
        List<PortalPanel> panels = new ArrayList<>();
        int sortNo = 1;

        panels.add(createPanel("checking_in", "打卡面板", "card", "system", "CheckCircle", "上下班打卡、定位、打卡记录", "{\"refreshInterval\": 30}", "/api/portal/panel/checkingIn/data", "portal/PanelCheckingIn", sortNo++, "1", "1", 12, 300));
        panels.add(createPanel("duty_management", "值班管理面板", "card", "system", "Schedule", "值班排班、人员选择", "{}", "/api/portal/panel/duty/data", "portal/PanelDutyManagement", sortNo++, "1", "1", 12, 400));
        panels.add(createPanel("weather", "天气面板", "card", "info", "Cloud", "实时天气展示", "{\"city\": \"auto\"}", null, "portal/PanelWeather", sortNo++, "1", "1", 6, 200));
        panels.add(createPanel("calendar", "日历面板", "card", "info", "Calendar", "日程视图", "{}", null, "portal/PanelCalendar", sortNo++, "1", "1", 6, 400));
        panels.add(createPanel("app_carousel", "应用面板", "card", "tool", "Apps", "应用快捷入口", "{\"columns\": 4}", null, "portal/PanelAppCarousel", sortNo++, "1", "1", 12, 200));
        panels.add(createPanel("meal", "套餐面板", "card", "business", "Restaurant", "餐饮配置和统计", "{}", "/api/portal/panel/meal/data", "portal/PanelMeal", sortNo++, "1", "1", 12, 300));
        panels.add(createPanel("data_center", "数据中心面板", "card", "business", "Data", "数据待办、统计", "{}", "/api/portal/panel/datacenter/data", "portal/PanelDataCenter", sortNo++, "1", "1", 12, 400));
        panels.add(createPanel("ranking", "排行榜面板", "card", "info", "Rank", "排名榜单", "{\"limit\": 10}", null, "portal/PanelRanking", sortNo++, "1", "1", 12, 300));
        panels.add(createPanel("quick_entry", "快捷入口", "card", "tool", "Flash", "快捷功能入口", "{\"showLabels\": true}", null, "portal/PanelQuickEntry", sortNo++, "1", "1", 12, 150));
        panels.add(createPanel("statistics", "数据统计", "chart", "business", "TrendCharts", "数据统计图表", "{\"chartTypes\": [\"line\", \"bar\"]}", null, "portal/PanelStatistics", sortNo++, "1", "1", 12, 350));
        panels.add(createPanel("todo_list", "待办任务", "list", "business", "Todo", "待办任务列表", "{\"showCompleted\": false}", null, "portal/PanelTodoList", sortNo++, "1", "1", 12, 350));
        panels.add(createPanel("notice", "通知公告", "list", "info", "Bell", "通知公告列表", "{\"showMore\": true}", null, "portal/PanelNotice", sortNo++, "1", "1", 12, 300));

        return panels;
    }

    private PortalPanel createPanel(String code, String name, String type, String category, String icon,
                                     String desc, String config, String api, String component,
                                     int sort, String status, String userConfig, int span, int height) {
        PortalPanel panel = new PortalPanel();
        panel.setId(null);
        panel.setPanelCode(code);
        panel.setPanelName(name);
        panel.setPanelType(type);
        panel.setCategory(category);
        panel.setIcon(icon);
        panel.setDescription(desc);
        panel.setConfigJson(config);
        panel.setDataApi(api);
        panel.setComponentPath(component);
        panel.setSortNo(sort);
        panel.setStatus(status);
        panel.setUserConfigurable(userConfig);
        panel.setDefaultSpan(span);
        panel.setDefaultHeight(height);
        panel.setDelFlag("0");
        return panel;
    }

    private List<PortalPanelVO> convertToVO(List<PortalPanel> panels) {
        return panels.stream().map(this::convertToVO).toList();
    }

    private PortalPanelVO convertToVO(PortalPanel panel) {
        PortalPanelVO vo = new PortalPanelVO();
        vo.setId(panel.getId());
        vo.setPanelCode(panel.getPanelCode());
        vo.setPanelName(panel.getPanelName());
        vo.setPanelType(panel.getPanelType());
        vo.setCategory(panel.getCategory());
        vo.setIcon(panel.getIcon());
        vo.setDescription(panel.getDescription());
        vo.setConfigJson(panel.getConfigJson());
        vo.setDataApi(panel.getDataApi());
        vo.setComponentPath(panel.getComponentPath());
        vo.setSortNo(panel.getSortNo());
        vo.setStatus(panel.getStatus());
        vo.setUserConfigurable(panel.getUserConfigurable());
        vo.setDefaultSpan(panel.getDefaultSpan());
        vo.setDefaultHeight(panel.getDefaultHeight());
        vo.setCreateTime(panel.getCreateTime());
        return vo;
    }
}
