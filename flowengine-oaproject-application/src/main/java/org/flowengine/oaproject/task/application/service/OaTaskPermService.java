package org.flowengine.oaproject.task.application.service;

import org.flowengine.oaproject.task.application.dto.TaskPermScopeVO;

/**
 * 任务权限服务（B-P4-04：字段可见范围 / 评论可见范围 / 数据范围）
 *
 * <p>角色来源采用扩展点设计：默认经 {@link #roleOf(Long)} 从会话读取，未配置时回退 MEMBER；
 * 如需对接真实 RBAC，重写 roleOf 即可，不影响调用方。
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaTaskPermService {

    String ROLE_SYSTEM = "SYSTEM";
    String ROLE_LEADER = "LEADER";
    String ROLE_MEMBER = "MEMBER";

    /**
     * 返回当前用户权限作用域。
     */
    TaskPermScopeVO scopeOf(Long userId);

    /**
     * 判断某敏感字段对用户是否可见（cost/actualHours/project 等）。
     */
    boolean canViewField(Long userId, String field);

    /**
     * 角色判定扩展点。
     */
    String roleOf(Long userId);

    /**
     * 数据范围允许的部门 ID 集合（M4 正式数据权限模型）。
     * 空集表示无部门维度限制（all 或 self）；dept/deptAndChild/custom 返回对应部门集合。
     */
    java.util.List<Long> scopeDeptIds(Long userId);
}