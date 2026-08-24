package org.flowengine.community.domain.service.knowledge;

import java.util.List;
import java.util.Map;

/**
 * 知识栏目用户权限服务（Domain Service）
 * <p>
 * 提供知识栏目用户权限的查询和操作接口，
 * 解耦 Application 层与 Infrastructure 层的 Mapper 依赖。
 * </p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface KnowledgeColumnUserService {

    /**
     * 根据栏目ID查询有权限的用户列表
     */
    List<Map<String, Object>> findUsersByColumnId(String columnId);

    /**
     * 根据栏目ID删除所有用户权限
     */
    void deleteByColumnId(String columnId);

    /**
     * 批量保存用户权限（Map包含字段：columnId, userId, userName, type, remark等）
     */
    void batchSave(List<Map<String, Object>> users);

    /**
     * 检查用户是否有栏目权限
     */
    boolean hasPermission(String columnId, String userId, Integer type);

    /**
     * 根据用户ID查询有权限的栏目列表
     */
    List<String> findColumnIdsByUserId(String userId);
}