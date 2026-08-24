package org.flowengine.community.domain.repository.knowledge;

import org.flowengine.community.domain.model.knowledge.aggregate.KnowledgeCategory;

import java.util.List;
import java.util.Optional;

/**
 * 知识分类仓储接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface KnowledgeCategoryRepository {

    /**
     * 根据ID查询分类
     *
     * @param id 分类ID
     * @return 分类
     */
    Optional<KnowledgeCategory> findById(String id);

    /**
     * 根据栏目ID查询所有分类
     *
     * @param columnId 栏目ID
     * @return 分类列表
     */
    List<KnowledgeCategory> findByColumnId(String columnId);

    /**
     * 根据模块ID查询所有分类
     *
     * @param moduleId 模块ID
     * @return 分类列表
     */
    List<KnowledgeCategory> findByModuleId(String moduleId);

    /**
     * 分页查询分类列表
     *
     * @param keyword  关键词
     * @param columnId 栏目ID
     * @param moduleId 模块ID
     * @param pageNo   页码
     * @param pageSize 每页数量
     * @return 分类列表
     */
    List<KnowledgeCategory> findList(String keyword, String columnId, String moduleId, int pageNo, int pageSize);

    /**
     * 统计分类数量
     *
     * @param keyword  关键词
     * @param columnId 栏目ID
     * @param moduleId 模块ID
     * @return 数量
     */
    int count(String keyword, String columnId, String moduleId);

    /**
     * 保存分类
     *
     * @param category 分类
     * @return 保存后的分类
     */
    KnowledgeCategory save(KnowledgeCategory category);

    /**
     * 更新分类
     *
     * @param category 分类
     * @return 更新后的分类
     */
    KnowledgeCategory update(KnowledgeCategory category);

    /**
     * 根据ID删除分类（逻辑删除）
     *
     * @param id       分类ID
     * @param updateBy 更新人
     */
    void deleteById(String id, String updateBy);

    /**
     * 批量删除分类（逻辑删除）
     *
     * @param ids      分类ID列表
     * @param updateBy 更新人
     * @return 删除数量
     */
    int batchDelete(List<String> ids, String updateBy);

    /**
     * 获取分类详情（包含用户权限信息）
     *
     * @param id 分类ID
     * @return 分类详情（包含用户列表）
     */
    Object findDetailWithUsers(String id);

    /**
     * 根据用户ID查询有权限的分类ID列表
     *
     * @param userId 用户ID
     * @return 分类ID列表
     */
    List<String> findClassIdsByUserId(String userId);

    /**
     * 检查用户是否有分类权限
     *
     * @param classId 分类ID
     * @param userId  用户ID
     * @param type    权限类型：1-查看 2-编辑 3-管理
     * @return 是否有权限
     */
    boolean hasPermission(String classId, String userId, int type);

    /**
     * 根据分类ID查询用户列表
     *
     * @param classId 分类ID
     * @return 用户权限信息列表
     */
    List<Object> findUsersByClassId(String classId);

    /**
     * 批量保存分类用户权限
     *
     * @param classId     分类ID
     * @param userPermissions 用户权限列表
     * @return 保存数量
     */
    int batchSaveUserPermissions(String classId, List<Object> userPermissions);

    /**
     * 根据分类ID删除所有用户权限
     *
     * @param classId 分类ID
     * @return 删除数量
     */
    int deleteUserPermissions(String classId);
}