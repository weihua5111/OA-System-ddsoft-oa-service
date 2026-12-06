package org.flowengine.oaproject.task.application.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 协同任务视图对象（doc §5 Task 字段对齐）
 *
 * @param taskNo        任务流水号
 * @param status        状态(9态)
 * @param statusName    状态名称
 * @param priority      优先级 1低/2中/3高/4紧急
 * @param parentId      父任务ID
 * @param rootId        根任务ID
 * @param level         层级深度
 * @param ownerId       负责人ID
 * @param creatorId     创建人ID
 * @param participantIds 参与人ID列表
 * @param ccIds         抄送人ID列表
 * @param assigneeType  分配方式
 * @param deptId        部门ID
 * @param projectId     项目ID
 * @param moduleId      模块ID
 * @param planStart     计划开始
 * @param planEnd       计划截止
 * @param actualStart   实际开始
 * @param actualEnd     实际完成
 * @param dueDate       截止日期
 * @param completeTime  完成时间
 * @param estHours      预计工时
 * @param actualHours   实际工时
 * @param storyPoints   故事点（项目任务表单并入后保留）
 * @param weight        权重
 * @param progress      进度0-100
 * @param riskLevel     风险等级
 * @param acceptanceCriteria 验收标准
 * @param tags          标签列表
 * @param watchers      关注人ID列表
 * @param readFlag      阅读标志
 * @param checklist     事项(可空)
 */
public record OaTaskVO(
        Long id,
        String taskNo,
        String title,
        String description,
        String type,
        String category,
        Integer status,
        String statusName,
        Integer priority,
        Long parentId,
        Long rootId,
        Integer level,
        Long ownerId,
        Long creatorId,
        List<Long> participantIds,
        List<Long> ccIds,
        String assigneeType,
        Long deptId,
        Long projectId,
        Long moduleId,
        LocalDateTime planStart,
        LocalDateTime planEnd,
        LocalDateTime actualStart,
        LocalDateTime actualEnd,
        LocalDateTime dueDate,
        LocalDateTime completeTime,
        Integer estHours,
        Integer actualHours,
        // 故事点：项目任务表单并入任务中心后保留的字段 20261206-chenweihua
        BigDecimal storyPoints,
        Integer weight,
        Integer progress,
        Integer riskLevel,
        String acceptanceCriteria,
        List<String> tags,
        List<Long> watchers,
        // 相关目标 / 相关项目 / 监控人（多选，CSV 列反解为列表）
        List<Long> goalIds,
        List<Long> projectIds,
        List<Long> monitorIds,
        Integer readFlag,
        Integer sortOrder,
        Long createBy,
        LocalDateTime createTime,
        Long updateBy,
        LocalDateTime updateTime,
        // P2-01 自定义字段值（JSON 文本）；P2-06 所属任务集
        String customFields,
        Long setId,
        // 外部任务同步字段（来源/业务关联/回跳地址）
        String source,
        Long sourceId,
        String bizType,
        Long bizId,
        String bizName,
        String sourceStatus,
        String sourceUrl
) {
}