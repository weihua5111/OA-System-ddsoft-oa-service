package org.flowengine.web.service.dto;

import lombok.Data;

/**
 * 统计数据 DTO
 *
 * @author 陈伟华 Team
 */
@Data
public class StatisticsDTO {
    /** 用户数量 */
    private Long userCount;
    /** 角色数量 */
    private Long roleCount;
    /** 菜单数量 */
    private Long menuCount;
    /** 部门数量 */
    private Long deptCount;
    /** 岗位数量 */
    private Long postCount;
    /** 在线用户数 */
    private Long onlineUserCount;
    /** 今日访问量 */
    private Long todayVisitCount;
    /** 总访问量 */
    private Long totalVisitCount;
    /** 任务数量 */
    private Long taskCount;
    /** 工作流数量 */
    private Long workflowCount;
}
