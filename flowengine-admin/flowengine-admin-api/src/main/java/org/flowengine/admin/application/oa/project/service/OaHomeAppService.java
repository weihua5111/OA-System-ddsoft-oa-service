package org.flowengine.admin.application.oa.project.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.oa.project.dto.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * OA首页应用服务
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class OaHomeAppService {

    public HomeInitDTO getInitData(String panelId) {
        log.info("首页初始化: panelId={}", panelId);
        HomeInitDTO initData = new HomeInitDTO();
        initData.setPanel(new HomePanelDTO());
        initData.setConfig(new ArrayList<>());
        initData.setApps(new ArrayList<>());
        initData.setUnreadCount(new UnreadCountDTO());
        initData.setFlowNum(new FlowNumDTO());
        return initData;
    }

    public HomePanelDTO getUserPanel() {
        log.info("获取用户首页面板");
        HomePanelDTO panel = new HomePanelDTO();
        panel.setPanelId("default");
        panel.setPanelName("默认面板");
        panel.setPanelData(new ArrayList<>());
        return panel;
    }

    public HomePanelDTO getPanelById(String panelId) {
        log.info("获取指定面板: panelId={}", panelId);
        return getUserPanel();
    }

    public void savePanel(HomePanelDTO panel) {
        log.info("保存用户面板配置");
    }

    public List<Map<String, Object>> getAppConfig() {
        log.info("获取首页应用配置");
        List<Map<String, Object>> config = new ArrayList<>();

        Map<String, Object> projectApp = new HashMap<>();
        projectApp.put("id", "project");
        projectApp.put("name", "项目管理");
        projectApp.put("icon", "project");
        projectApp.put("url", "/project");
        config.add(projectApp);

        Map<String, Object> taskApp = new HashMap<>();
        taskApp.put("id", "task");
        taskApp.put("name", "任务管理");
        taskApp.put("icon", "task");
        taskApp.put("url", "/task");
        config.add(taskApp);

        Map<String, Object> calendarApp = new HashMap<>();
        calendarApp.put("id", "calendar");
        calendarApp.put("name", "日历");
        calendarApp.put("icon", "calendar");
        calendarApp.put("url", "/calendar");
        config.add(calendarApp);

        return config;
    }
}
