package org.flowengine.web.service.dto;

import lombok.Data;
import java.util.List;

/**
 * 首页数据 DTO
 *
 * @author 陈伟华 Team
 */
@Data
public class HomeDataDTO {
    /**  用户总数 */
    private Long totalUserCount;
    /** 总访问量 */
    private Long totalVisitCount;
    /** 今日登录次数 */
    private Long todayLoginCount;
    /** 今日注册次数 */
    private Long todayRegisterCount;
    /** 待处理任务数 */
    private Long pendingTaskCount;
    /** 通知列表 */
    private List<Object> noticeList;
    /** 快捷操作列表 */
    private List<Object> quickActions;
}
