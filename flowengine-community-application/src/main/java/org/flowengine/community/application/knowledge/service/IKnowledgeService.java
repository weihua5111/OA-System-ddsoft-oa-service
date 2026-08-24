package org.flowengine.community.application.knowledge.service;

import org.flowengine.community.application.knowledge.dto.*;

import java.util.List;
import java.util.Map;

/**
 * 知识库服务接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface IKnowledgeService {

    // ==================== 知识栏目管理 ====================

    /**
     * 分页查询知识栏目列表
     *
     * @param keyword 关键词（名称、描述）
     * @param moduleId 模块ID
     * @param pageNo 页码
     * @param pageSize 每页大小
     * @return 分页结果
     */
    Map<String, Object> findColumnPage(String keyword, String moduleId, int pageNo, int pageSize);

    /**
     * 获取知识栏目详情
     *
     * @param id 栏目ID
     * @return 栏目详情
     */
    Map<String, Object> getColumnDetail(String id);

    /**
     * 根据模块ID查询所有栏目
     *
     * @param moduleId 模块ID
     * @return 栏目列表
     */
    List<Map<String, Object>> findColumnsByModuleId(String moduleId);

    /**
     * 创建知识栏目
     *
     * @param request 创建请求
     * @param operator 操作人
     * @param operatorName 操作人名称
     * @return 新增的栏目ID
     */
    Long createColumn(KnowledgeColumnSaveRequest request, String operator, String operatorName);

    /**
     * 更新知识栏目
     *
     * @param id 栏目ID
     * @param request 更新请求
     * @param operator 操作人
     * @param operatorName 操作人名称
     * @return 是否成功
     */
    boolean updateColumn(String id, KnowledgeColumnSaveRequest request, String operator, String operatorName);

    /**
     * 删除知识栏目
     *
     * @param id 栏目ID
     * @param operator 操作人
     * @return 是否成功
     */
    boolean deleteColumn(String id, String operator);

    /**
     * 批量删除知识栏目
     *
     * @param ids 栏目ID列表
     * @param operator 操作人
     * @return 删除数量
     */
    int deleteColumns(List<String> ids, String operator);

    // ==================== 知识分类管理 ====================

    /**
     * 分页查询知识分类列表
     *
     * @param keyword 关键词（名称、描述）
     * @param columnId 栏目ID
     * @param moduleId 模块ID
     * @param pageNo 页码
     * @param pageSize 每页大小
     * @return 分页结果
     */
    Map<String, Object> findClassPage(String keyword, String columnId, String moduleId, int pageNo, int pageSize);

    /**
     * 获取知识分类详情
     *
     * @param id 分类ID
     * @return 分类详情
     */
    Map<String, Object> getClassDetail(String id);

    /**
     * 根据栏目ID查询所有分类
     *
     * @param columnId 栏目ID
     * @return 分类列表
     */
    List<Map<String, Object>> findClassesByColumnId(String columnId);

    /**
     * 创建知识分类
     *
     * @param request 创建请求
     * @param operator 操作人
     * @param operatorName 操作人名称
     * @return 新增的分类ID
     */
    Long createClass(KnowledgeClassSaveRequest request, String operator, String operatorName);

    /**
     * 更新知识分类
     *
     * @param id 分类ID
     * @param request 更新请求
     * @param operator 操作人
     * @param operatorName 操作人名称
     * @return 是否成功
     */
    boolean updateClass(String id, KnowledgeClassSaveRequest request, String operator, String operatorName);

    /**
     * 删除知识分类
     *
     * @param id 分类ID
     * @param operator 操作人
     * @return 是否成功
     */
    boolean deleteClass(String id, String operator);

    /**
     * 批量删除知识分类
     *
     * @param ids 分类ID列表
     * @param operator 操作人
     * @return 删除数量
     */
    int deleteClasses(List<String> ids, String operator);

    // ==================== 栏目权限管理 ====================

    /**
     * 获取栏目用户权限列表
     *
     * @param columnId 栏目ID
     * @return 用户权限列表
     */
    List<Map<String, Object>> getColumnUsers(String columnId);

    /**
     * 设置栏目用户权限
     *
     * @param request 权限设置请求
     * @param operator 操作人
     * @param operatorName 操作人名称
     * @return 是否成功
     */
    boolean setColumnPermissions(KnowledgeColumnPermissionRequest request, String operator, String operatorName);

    /**
     * 检查用户是否有栏目权限
     *
     * @param columnId 栏目ID
     * @param userId 用户ID
     * @param type 权限类型
     * @return 是否有权限
     */
    boolean checkColumnPermission(String columnId, String userId, Integer type);

    // ==================== 分类权限管理 ====================

    /**
     * 获取分类用户权限列表
     *
     * @param classId 分类ID
     * @return 用户权限列表
     */
    List<Map<String, Object>> getClassUsers(String classId);

    /**
     * 设置分类用户权限
     *
     * @param classId 分类ID
     * @param users 用户权限列表
     * @param operator 操作人
     * @param operatorName 操作人名称
     * @return 是否成功
     */
    boolean setClassPermissions(String classId, List<KnowledgeColumnPermissionRequest.UserPermissionDTO> users,
                               String operator, String operatorName);

    // ==================== 统计查询 ====================

    /**
     * 获取知识库统计信息
     *
     * @param moduleId 模块ID
     * @return 统计信息
     */
    Map<String, Object> getKnowledgeStatistics(String moduleId);
}
