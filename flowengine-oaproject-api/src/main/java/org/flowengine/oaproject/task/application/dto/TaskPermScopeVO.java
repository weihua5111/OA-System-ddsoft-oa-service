package org.flowengine.oaproject.task.application.dto;

import java.util.List;

/**
 * 任务权限作用域视图（B-P4-04）
 *
 * @param userId         用户ID
 * @param role           角色 SYSTEM/LEADER/MEMBER（未配置时默认 MEMBER）
 * @param dataScope      数据范围 self本人/dept部门/all全部
 * @param visibleFields  当前用户可见的敏感字段白名单
 * @param commentScope   评论可见范围 self/all
 * @author 陈伟华
 * @since JDK 25
 */
public record TaskPermScopeVO(
        Long userId,
        String role,
        String dataScope,
        List<String> visibleFields,
        String commentScope
) {
}