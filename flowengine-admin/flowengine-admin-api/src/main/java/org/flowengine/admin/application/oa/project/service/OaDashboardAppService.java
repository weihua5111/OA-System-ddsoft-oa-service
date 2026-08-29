package org.flowengine.admin.application.oa.project.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.oa.project.dto.*;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 首页仪表盘应用服务
 * 提供仪表盘数据、任务、待办、快捷应用等接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class OaDashboardAppService {

    public DashboardDataDTO getDashboardData(String project) {
        log.info("获取仪表盘数据: project={}", project);
        Long userId = LoginHelper.getUserId();
        log.info("当前用户ID: {}", userId);

        DashboardDataDTO data = new DashboardDataDTO();
        data.setUserCount(0);
        data.setOnlineCount(0);
        data.setTaskCount(0);
        data.setNoticeCount(0);
        data.setProjectNews(new ArrayList<>());
        return data;
    }

    public List<TaskItemVO> getTaskList() {
        log.info("获取前端任务列表");
        return new ArrayList<>();
    }

    public TaskStatisticsVO getTaskStatistics() {
        log.info("获取前端任务统计");
        TaskStatisticsVO vo = new TaskStatisticsVO();
        vo.setTotal(0);
        vo.setOngoing(0);
        vo.setOvertime(0);
        vo.setCompleted(0);
        return vo;
    }

    public List<BacklogItemVO> getBacklogList() {
        log.info("获取前端待办列表");
        return new ArrayList<>();
    }

    public BacklogStatisticsVO getBacklogStatistics() {
        log.info("获取前端待办统计");
        BacklogStatisticsVO vo = new BacklogStatisticsVO();
        vo.setTotal(0);
        vo.setPending(0);
        vo.setProcessing(0);
        vo.setCompleted(0);
        return vo;
    }

    public List<QuickAppDTO> getQuickAppList() {
        log.info("获取快捷应用列表");
        List<QuickAppDTO> apps = new ArrayList<>();

        QuickAppDTO projectApp = new QuickAppDTO();
        projectApp.setId("project");
        projectApp.setName("项目管理");
        projectApp.setIcon("project");
        projectApp.setUrl("/project");
        projectApp.setOrder(1);
        apps.add(projectApp);

        QuickAppDTO taskApp = new QuickAppDTO();
        taskApp.setId("task");
        taskApp.setName("任务管理");
        taskApp.setIcon("task");
        taskApp.setUrl("/task");
        taskApp.setOrder(2);
        apps.add(taskApp);

        QuickAppDTO calendarApp = new QuickAppDTO();
        calendarApp.setId("calendar");
        calendarApp.setName("日历");
        calendarApp.setIcon("calendar");
        calendarApp.setUrl("/calendar");
        calendarApp.setOrder(3);
        apps.add(calendarApp);

        QuickAppDTO meetingApp = new QuickAppDTO();
        meetingApp.setId("meeting");
        meetingApp.setName("会议");
        meetingApp.setIcon("meeting");
        meetingApp.setUrl("/meeting");
        meetingApp.setOrder(4);
        apps.add(meetingApp);

        return apps;
    }

    public void removeQuickApp(String id) {
        log.info("移除快捷应用: id={}", id);
    }

    public String addQuickApp(QuickAppDTO dto) {
        log.info("添加快捷应用: name={}", dto.getName());
        return UUID.randomUUID().toString();
    }
}
