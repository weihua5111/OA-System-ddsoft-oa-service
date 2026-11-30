package org.flowengine.domain.model.form.repository;

import org.flowengine.domain.model.form.aggregate.AppForm;

import java.util.List;
import java.util.Optional;

/**
 *
 * 定义应用表单的领域仓储操作规范
 *
 */
public interface AppFormRepository {

    // ==================== 基础 CRUD ====================

    /**
     *
     * @param id 应用ID
     * @return 应用表单
     */
    Optional<AppForm> findById(String id);

    /**
     *
     * @param uuid 唯一标识
     * @return 应用表单
     */
    Optional<AppForm> findByUuid(String uuid);

    /**
     *
     * @param appForm 应用表单聚合根
     * @return 保存后的应用表单
     */
    AppForm save(AppForm appForm);

    /**
     *
     * @param appForms 应用表单列表
     * @return 保存后的应用表单列表
     */
    List<AppForm> saveAll(List<AppForm> appForms);

    /**
     *
     * @param id 应用ID
     * @return true 表示删除成功
     */
    boolean deleteById(String id);

    /**
     *
     * @param ids 应用ID列表
     * @return 删除数量
     */
    int deleteByIds(List<String> ids);

    // ==================== 查询操作 ====================

    /**
     *
     * @param appName 应用名称
     * @return 匹配的应用列表
     */
    List<AppForm> findByAppNameLike(String appName);

    /**
     *
     * @param appGroup 分类ID
     * @return 该分类下的应用列表
     */
    List<AppForm> findByAppGroup(String appGroup);

    /**
     *
     * @param appGroup 分类ID
     * @param appShowStatus 显示状态
     * @return 匹配的应用列表
     */
    List<AppForm> findByAppGroupAndShowStatus(String appGroup, Integer appShowStatus);

    /**
     *
     * @param tableFormId 表单ID
     * @return 关联该表单的应用列表
     */
    List<AppForm> findByTableFormId(String tableFormId);

    /**
     *
     * @param busFlowId 业务流程ID
     * @return 关联该流程的应用列表
     */
    List<AppForm> findByBusFlowId(String busFlowId);

    /**
     *
     * @return 显示中的应用列表
     */
    List<AppForm> findAllVisible();

    /**
     *
     * @param userId 用户ID
     * @param limit 返回数量
     * @return 最近使用的应用列表
     */
    List<AppForm> findRecentlyUsed(String userId, int limit);

    // ==================== 统计操作 ====================

    /**
     *
     * @param appGroup 分类ID
     * @return 应用数量
     */
    long countByAppGroup(String appGroup);

    /**
     *
     * @param appShowStatus 显示状态
     * @return 应用数量
     */
    long countByShowStatus(Integer appShowStatus);

    // ==================== 更新操作 ====================

    /**
     *
     * @param id 应用ID
     * @param appShowStatus 显示状态
     * @return true 表示更新成功
     */
    boolean updateShowStatus(String id, Integer appShowStatus);

    /**
     *
     * @param ids 应用ID列表
     * @param appShowStatus 显示状态
     * @return 更新数量
     */
    int batchUpdateShowStatus(List<String> ids, Integer appShowStatus);

    /**
     *
     * @param id 应用ID
     * @param sortNo 排序号
     * @return true 表示更新成功
     */
    boolean updateSortNo(String id, Integer sortNo);

    /**
     *
     * @param id 应用ID
     * @param appGroup 新分类ID
     * @return true 表示更新成功
     */
    boolean updateAppGroup(String id, String appGroup);

    /**
     *
     * @param id 应用ID
     * @param busFlowId 业务流程ID
     * @param busFlowStepId 业务流程步骤ID
     * @return true 表示更新成功
     */
    boolean updateBusFlow(String id, String busFlowId, String busFlowStepId);

    /**
     *
     * @param id 应用ID
     * @param tableFormId 表单ID
     * @return true 表示更新成功
     */
    boolean updateTableFormId(String id, String tableFormId);

    // ==================== 快捷应用操作 ====================

    /**
     *
     * @param appId 应用ID
     * @param userId 用户ID
     * @param sort 排序号
     * @return true 表示添加成功
     */
    boolean addQuicklyApp(String appId, String userId, Integer sort);

    /**
     *
     * @param appId 应用ID
     * @param userId 用户ID
     * @return true 表示移除成功
     */
    boolean removeQuicklyApp(String appId, String userId);

    /**
     *
     * @param userId 用户ID
     * @return 快捷应用列表
     */
    List<AppForm> findQuicklyApps(String userId);

    /**
     *
     * @param userId 用户ID
     * @param appIds 排序后的应用ID列表
     * @return true 表示更新成功
     */
    boolean batchUpdateQuicklyAppSort(String userId, List<String> appIds);
}
