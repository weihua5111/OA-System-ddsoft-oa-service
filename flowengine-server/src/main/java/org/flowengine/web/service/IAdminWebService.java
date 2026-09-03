package org.flowengine.web.service;

import org.flowengine.web.service.dto.HomeDataDTO;
import org.flowengine.web.service.dto.SystemInfoDTO;
import org.flowengine.web.service.dto.UserInfoDTO;
import org.flowengine.web.service.dto.MenuInfoDTO;
import org.flowengine.web.service.dto.NoticeInfoDTO;
import org.flowengine.web.service.dto.StatisticsDTO;

/**
 * AdminWeb 管理后台服务接口
 *
 * @author 陈伟华 Team
 */
public interface IAdminWebService {

    /**
     * 获取首页聚合数据
     *
     * @return 首页数据DTO
     */
    HomeDataDTO getHomeData();

    /**
     * 获取系统运行信息
     *
     * @return 系统信息DTO
     */
    SystemInfoDTO getSystemInfo();

    /**
     * 获取当前用户信息
     *
     * @return 用户信息DTO
     */
    UserInfoDTO getUserInfo();

    /**
     * 获取菜单权限信息
     *
     * @return 菜单信息DTO
     */
    MenuInfoDTO getMenuInfo();

    /**
     * 获取通知公告信息
     *
     * @return 通知信息DTO
     */
    NoticeInfoDTO getNoticeInfo();

    /**
     * 获取统计数据
     *
     * @return 统计数据DTO
     */
    StatisticsDTO getStatistics();
}
