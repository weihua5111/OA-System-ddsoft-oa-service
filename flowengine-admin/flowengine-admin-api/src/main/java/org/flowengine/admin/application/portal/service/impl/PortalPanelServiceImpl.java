package org.flowengine.admin.application.portal.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.portal.dto.PortalPanelSaveDTO;
import org.flowengine.admin.application.portal.service.PortalPanelService;
import org.flowengine.admin.application.portal.service.PortalUserLayoutService;
import org.flowengine.admin.application.portal.vo.*;
import org.flowengine.admin.domain.entity.PortalPanelEntity;
import org.flowengine.admin.domain.entity.PortalUserLayoutEntity;
import org.flowengine.admin.infrastructure.mapper.PortalPanelMapper;
import org.flowengine.admin.infrastructure.mapper.PortalUserLayoutMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 门户面板服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PortalPanelServiceImpl implements PortalPanelService {

    private final PortalPanelMapper panelMapper;
    private final PortalUserLayoutMapper layoutMapper;
    private final PortalUserLayoutService layoutService;
    private final ObjectMapper objectMapper;

    @Override
    public List<PortalPanelEntity> getEnabledPanels() {
        return panelMapper.selectEnabledPanels();
    }

    @Override
    public List<PortalPanelEntity> getAllPanels() {
        return panelMapper.selectAllPanels();
    }

    @Override
    public List<PortalPanelEntity> getPanelsByCategory(String category) {
        return panelMapper.selectByCategory(category);
    }

    @Override
    public PortalPanelEntity getPanelByCode(String panelCode) {
        return panelMapper.selectByPanelCode(panelCode);
    }

    @Override
    public PortalPanelEntity getPanelById(String id) {
        return panelMapper.selectById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean savePanel(PortalPanelSaveDTO dto) {
        PortalPanelEntity entity = new PortalPanelEntity();
        BeanUtil.copyProperties(dto, entity);

        if (dto.getId() != null && !dto.getId().isEmpty()) {
            entity.setUpdateTime(LocalDateTime.now());
            return panelMapper.updatePanel(entity) > 0;
        } else {
            entity.setId(IdUtil.fastSimpleUUID());
            entity.setDelFlag("0");
            entity.setCreateTime(LocalDateTime.now());
            entity.setUpdateTime(LocalDateTime.now());
            return panelMapper.insertPanel(entity) > 0;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deletePanel(String id) {
        return panelMapper.deleteById(id) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updatePanelStatus(String id, String status) {
        return panelMapper.updateStatus(id, status) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void initDefaultPanels() {
        List<PortalPanelEntity> existingPanels = panelMapper.selectAllPanels();
        if (!existingPanels.isEmpty()) {
            log.info("默认面板已存在，跳过初始化");
            return;
        }

        List<PortalPanelEntity> defaultPanels = createDefaultPanels();
        for (PortalPanelEntity panel : defaultPanels) {
            panelMapper.insertPanel(panel);
        }
        log.info("已初始化 {} 个默认面板", defaultPanels.size());
    }

    @Override
    public HomePanelDataVO getHomePanelData(Long userId, String layoutType) {
        HomePanelDataVO result = new HomePanelDataVO();

        PortalUserLayoutEntity layout = layoutMapper.selectDefaultLayout(userId, layoutType);
        if (layout == null) {
            layoutService.initUserLayout(userId);
            layout = layoutMapper.selectDefaultLayout(userId, layoutType);
        }

        if (layout != null) {
            PortalLayoutVO layoutVO = new PortalLayoutVO();
            layoutVO.setId(layout.getId());
            layoutVO.setUserId(layout.getUserId());
            layoutVO.setLayoutName(layout.getLayoutName());
            layoutVO.setLayoutType(layout.getLayoutType());
            layoutVO.setLayoutConfig(layout.getLayoutConfig());
            layoutVO.setIsDefault(layout.getIsDefault());
            layoutVO.setStatus(layout.getStatus());
            layoutVO.setSortNo(layout.getSortNo());
            layoutVO.setRemark(layout.getRemark());
            layoutVO.setCreateTime(layout.getCreateTime() != null ? layout.getCreateTime().toString() : null);
            layoutVO.setUpdateTime(layout.getUpdateTime() != null ? layout.getUpdateTime().toString() : null);
            result.setLayout(layoutVO);

            List<PanelItemVO> panels = parseLayoutConfig(layout.getLayoutConfig());
            result.setPanels(panels);
        } else {
            result.setPanels(new ArrayList<>());
        }

        result.setTodoStatistics(generateMockTodoStatistics());
        result.setFlowStatistics(generateMockFlowStatistics());
        result.setProjectOverview(generateMockProjectOverview());

        return result;
    }

    private List<PortalPanelEntity> createDefaultPanels() {
        List<PortalPanelEntity> panels = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();

        panels.add(createPanel("flow_todo", "流程待办", "flow", "workflow",
            "i-carbon:task-complete", "显示待办流程和统计", "{}", "/portal/panel/data/todo",
            "flow_todo", 1, "1", "12", "300", now));

        panels.add(createPanel("flow_pie", "流程统计", "flow", "workflow",
            "i-carbon:chart-pie", "流程状态饼图和柱状图", "{}", "/portal/panel/data/flow",
            "flow_pie", 2, "1", "12", "350", now));

        panels.add(createPanel("user_info", "用户信息", "custom", "user",
            "i-carbon:user", "用户信息和快捷入口", "{\"style\":\"styleOne\",\"backgroundType\":1,\"backgroundColor\":\"linear-gradient(135deg, #667eea 0%, #764ba2 100%)\"}",
            "/portal/panel/data/user", "user_info", 3, "0", "12", "200", now));

        panels.add(createPanel("project", "项目管理", "project", "project",
            "i-carbon:folder-details", "项目列表和进度", "{}", "/portal/panel/data/project",
            "project", 4, "1", "12", "300", now));

        panels.add(createPanel("excel_data", "Excel数据", "data", "data",
            "i-carbon:table", "Excel数据导入和展示", "{}", "/portal/panel/data/excel",
            "excel_data", 5, "1", "12", "400", now));

        panels.add(createPanel("custom_layout", "自定义布局", "custom", "custom",
            "i-carbon:layout", "自由组合的面板布局", "{}", "/portal/panel/data/custom",
            "custom_layout", 6, "1", "12", "300", now));

        return panels;
    }

    private PortalPanelEntity createPanel(String panelCode, String panelName, String panelType,
            String category, String icon, String description, String configJson,
            String dataApi, String componentPath, int sortNo, String status,
            String defaultSpan, String defaultHeight, LocalDateTime now) {
        PortalPanelEntity panel = new PortalPanelEntity();
        panel.setId(IdUtil.fastSimpleUUID());
        panel.setPanelCode(panelCode);
        panel.setPanelName(panelName);
        panel.setPanelType(panelType);
        panel.setCategory(category);
        panel.setIcon(icon);
        panel.setDescription(description);
        panel.setConfigJson(configJson);
        panel.setDataApi(dataApi);
        panel.setComponentPath(componentPath);
        panel.setSortNo(sortNo);
        panel.setStatus(status);
        panel.setUserConfigurable("1");
        panel.setDefaultSpan(Integer.parseInt(defaultSpan));
        panel.setDefaultHeight(Integer.parseInt(defaultHeight));
        panel.setCreateBy("system");
        panel.setCreateTime(now);
        panel.setUpdateBy("system");
        panel.setUpdateTime(now);
        panel.setDelFlag("0");
        return panel;
    }

    private List<PanelItemVO> parseLayoutConfig(String layoutConfig) {
        List<PanelItemVO> panels = new ArrayList<>();
        if (layoutConfig == null || layoutConfig.isEmpty()) {
            return panels;
        }
        try {
            List<java.util.Map<String, Object>> configList = objectMapper.readValue(
                    layoutConfig, new TypeReference<List<java.util.Map<String, Object>>>() {});
            if (configList != null) {
                for (int i = 0; i < configList.size(); i++) {
                    java.util.Map<String, Object> map = configList.get(i);
                    PanelItemVO vo = new PanelItemVO();
                    vo.setInstanceId(map.get("instanceId") != null ? map.get("instanceId").toString() : "panel_" + i);
                    vo.setPanelId(map.get("panelId") != null ? map.get("panelId").toString() : "");
                    vo.setPanelCode(map.get("panelCode") != null ? map.get("panelCode").toString() : "");
                    vo.setPanelName(map.get("panelName") != null ? map.get("panelName").toString() : "");
                    vo.setComponentPath(map.get("componentPath") != null ? map.get("componentPath").toString() : "");
                    vo.setConfigJson(map.get("configJson") != null ? map.get("configJson").toString() : "{}");
                    vo.setDataApi(map.get("dataApi") != null ? map.get("dataApi").toString() : "");
                    vo.setSpan(map.get("span") != null ? Integer.parseInt(map.get("span").toString()) : 12);
                    vo.setHeight(map.get("height") != null ? Integer.parseInt(map.get("height").toString()) : 300);
                    vo.setX(map.get("x") != null ? Integer.parseInt(map.get("x").toString()) : 0);
                    vo.setY(map.get("y") != null ? Integer.parseInt(map.get("y").toString()) : 0);
                    vo.setSort(map.get("sort") != null ? Integer.parseInt(map.get("sort").toString()) : i);
                    vo.setCollapsed(map.get("collapsed") != null && Boolean.parseBoolean(map.get("collapsed").toString()));
                    panels.add(vo);
                }
            }
        } catch (Exception e) {
            log.warn("解析布局配置失败: {}", e.getMessage());
        }
        return panels;
    }

    private TodoStatisticsVO generateMockTodoStatistics() {
        TodoStatisticsVO vo = new TodoStatisticsVO();
        vo.setDaiBanCount(12);
        vo.setZaiBanCount(8);
        vo.setDaiYueCount(5);
        vo.setYiBanCount(28);
        vo.setMonthAdd(8);
        vo.setNormalCount(20);
        vo.setEarlyWarningCount(3);
        vo.setTimeoutCount(2);
        vo.setCompletionRate(82);
        return vo;
    }

    private FlowStatisticsVO generateMockFlowStatistics() {
        FlowStatisticsVO vo = new FlowStatisticsVO();

        List<PieChartItemVO> pieData = new ArrayList<>();
        pieData.add(createPieItem("审批中", 15));
        pieData.add(createPieItem("已完成", 58));
        pieData.add(createPieItem("已驳回", 12));
        pieData.add(createPieItem("已撤回", 8));
        vo.setPieData(pieData);

        List<HistogramItemVO> histogramData = new ArrayList<>();
        String[] months = {"1月", "2月", "3月", "4月", "5月", "6月", "7月", "8月", "9月", "10月", "11月", "12月"};
        int[] myApply = {22, 35, 45, 88, 52, 28, 32, 42, 38, 55, 35, 22};
        int[] myHandle = {18, 28, 42, 105, 65, 42, 48, 55, 45, 68, 42, 28};

        for (int i = 0; i < months.length; i++) {
            histogramData.add(createHistogramItem("我申请", months[i], myApply[i]));
            histogramData.add(createHistogramItem("我办理", months[i], myHandle[i]));
        }
        vo.setHistogramData(histogramData);

        vo.setTotalCount(93);
        vo.setPendingCount(15);
        vo.setCompletedCount(58);
        vo.setRejectedCount(12);
        vo.setWithdrawnCount(8);

        return vo;
    }

    private PieChartItemVO createPieItem(String name, int num) {
        PieChartItemVO vo = new PieChartItemVO();
        vo.setName(name);
        vo.setNum(num);
        return vo;
    }

    private HistogramItemVO createHistogramItem(String name, String month, int count) {
        HistogramItemVO vo = new HistogramItemVO();
        vo.setName(name);
        vo.setMonth(month);
        vo.setCount(count);
        return vo;
    }

    private ProjectOverviewVO generateMockProjectOverview() {
        ProjectOverviewVO vo = new ProjectOverviewVO();
        vo.setTotalCount(8);
        vo.setInProgressCount(5);
        vo.setCompletedCount(2);
        vo.setOverdueCount(1);

        List<ProjectItemVO> projects = new ArrayList<>();
        projects.add(createProjectItem("1", "OA系统升级项目", "张三", 85, "进行中", "2026-05-01", "2026-04-18"));
        projects.add(createProjectItem("2", "移动端App开发", "李四", 60, "进行中", "2026-06-15", "2026-04-17"));
        projects.add(createProjectItem("3", "数据迁移项目", "王五", 100, "已完成", "2026-03-30", "2026-03-28"));
        projects.add(createProjectItem("4", "安全审计项目", "赵六", 45, "进行中", "2026-05-20", "2026-04-15"));
        projects.add(createProjectItem("5", "培训管理系统", "钱七", 30, "进行中", "2026-07-01", "2026-04-12"));
        vo.setProjects(projects);

        List<ProjectPercentVO> percentages = new ArrayList<>();
        percentages.add(createProjectPercent("进行中", 5, 62.5));
        percentages.add(createProjectPercent("已完成", 2, 25.0));
        percentages.add(createProjectPercent("逾期", 1, 12.5));
        vo.setPercentages(percentages);

        return vo;
    }

    private ProjectItemVO createProjectItem(String id, String name, String leaderName,
            int progress, String status, String deadline, String updateTime) {
        ProjectItemVO vo = new ProjectItemVO();
        vo.setId(id);
        vo.setName(name);
        vo.setLeaderName(leaderName);
        vo.setProgress(progress);
        vo.setStatus(status);
        vo.setDeadline(deadline);
        vo.setUpdateTime(updateTime);
        return vo;
    }

    private ProjectPercentVO createProjectPercent(String name, int count, double percent) {
        ProjectPercentVO vo = new ProjectPercentVO();
        vo.setName(name);
        vo.setCount(count);
        vo.setPercent(percent);
        return vo;
    }
}
