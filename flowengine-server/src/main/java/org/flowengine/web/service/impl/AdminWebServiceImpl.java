package org.flowengine.web.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.web.service.IAdminWebService;
import org.flowengine.web.service.dto.*;
import org.springframework.stereotype.Service;

import java.util.Collections;

/**
 * AdminWeb 管理后台服务实现
 *
 * @author 陈伟华 Team
 */
@Slf4j
@Service
public class AdminWebServiceImpl implements IAdminWebService {

    @Override
    public HomeDataDTO getHomeData() {
        HomeDataDTO dto = new HomeDataDTO();
        dto.setTotalUserCount(0L);
        dto.setTotalVisitCount(0L);
        dto.setTodayLoginCount(0L);
        dto.setTodayRegisterCount(0L);
        dto.setPendingTaskCount(0L);
        dto.setNoticeList(Collections.emptyList());
        dto.setQuickActions(Collections.emptyList());
        return dto;
    }

    @Override
    public SystemInfoDTO getSystemInfo() {
        SystemInfoDTO dto = new SystemInfoDTO();
        dto.setSystemName("FlowEngine");
        dto.setVersion("6.0.0");
        dto.setJavaVersion(System.getProperty("java.version"));
        dto.setOsName(System.getProperty("os.name"));
        dto.setOsArch(System.getProperty("os.arch"));
        dto.setOsVersion(System.getProperty("os.version"));
        dto.setServerInfo("Spring Boot");
        dto.setUptime("0");
        dto.setMemoryUsed(0L);
        dto.setMemoryTotal(0L);
        dto.setDiskTotal(0L);
        dto.setDiskUsed(0L);
        return dto;
    }

    @Override
    public UserInfoDTO getUserInfo() {
        UserInfoDTO dto = new UserInfoDTO();
        dto.setUserId(0L);
        dto.setUsername("");
        dto.setNickname("");
        dto.setTenantId("");
        dto.setDeptId(0L);
        dto.setDeptName("");
        dto.setUserType("");
        dto.setRoles(Collections.emptyList());
        dto.setPosts(Collections.emptyList());
        dto.setMenuPermission("");
        dto.setRolePermission("");
        return dto;
    }

    @Override
    public MenuInfoDTO getMenuInfo() {
        MenuInfoDTO dto = new MenuInfoDTO();
        dto.setMenuTree(Collections.emptyList());
        dto.setPermissions(Collections.emptyList());
        dto.setButtons(Collections.emptyList());
        return dto;
    }

    @Override
    public NoticeInfoDTO getNoticeInfo() {
        NoticeInfoDTO dto = new NoticeInfoDTO();
        dto.setTotal(0L);
        dto.setUnreadCount(0L);
        dto.setNoticeList(Collections.emptyList());
        dto.setAnnouncementList(Collections.emptyList());
        return dto;
    }

    @Override
    public StatisticsDTO getStatistics() {
        StatisticsDTO dto = new StatisticsDTO();
        dto.setUserCount(0L);
        dto.setRoleCount(0L);
        dto.setMenuCount(0L);
        dto.setDeptCount(0L);
        dto.setPostCount(0L);
        dto.setOnlineUserCount(0L);
        dto.setTodayVisitCount(0L);
        dto.setTotalVisitCount(0L);
        dto.setTaskCount(0L);
        dto.setWorkflowCount(0L);
        return dto;
    }
}
