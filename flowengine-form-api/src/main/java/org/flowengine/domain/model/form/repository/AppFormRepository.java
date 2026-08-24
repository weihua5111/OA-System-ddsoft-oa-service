package org.flowengine.domain.model.form.repository;

import org.flowengine.domain.model.form.aggregate.AppForm;

import java.util.List;
import java.util.Optional;

/**
 * 20260402-应用表单仓储接口
 *
 * 定义应用表单的领域仓储操作规范
 *
 * @author 陈伟华
 */
public interface AppFormRepository {

    // ==================== 基础 CRUD ====================

    /**
     * 20260402-根据ID查询应用表单
     *
     * @param id 应用ID
     * @return 应用表单
     */
    Optional<AppForm> findById(String id);

    /**
     * 20260402-根据UUID查询应用表单
     *
     * @param uuid 唯一标识
     * @return 应用表单
     */
    Optional<AppForm> findByUuid(String uuid);

    /**
     * 20260402-保存应用表单
     *
     * @param appForm 应用表单聚合根
     * @return 保存后的应用表单
     */
    AppForm save(AppForm appForm);

    /**
     * 20260402-批量保存应用表单
     *
     * @param appForms 应用表单列表
     * @return 保存后的应用表单列表
     */
    List<AppForm> saveAll(List<AppForm> appForms);

    /**
     * 20260402-删除应用表单
     *
     * @param id 应用ID
     * @return true 表示删除成功
     */
    boolean deleteById(String id);

    /**
     * 20260402-批量删除应用表单
     *
     * @param ids 应用ID列表
     * @return 删除数量
     */
    int deleteByIds(List<String> ids);

    // ==================== 查询操作 ====================

    /**
     * 20260402-根据应用名称模糊查询
     *
     * @param appName 应用名称
     * @return 匹配的应用列表
     */
    List<AppForm> findByAppNameLike(String appName);

    /**
     * 20260402-根据分类ID查询应用列表
     *
     * @param appGroup 分类ID
     * @return 该分类下的应用列表
     */
    List<AppForm> findByAppGroup(String appGroup);

    /**
     * 20260402-根据分类ID查询显示状态的应用
     *
     * @param appGroup 分类ID
     * @param appShowStatus 显示状态
     * @return 匹配的应用列表
     */
    List<AppForm> findByAppGroupAndShowStatus(String appGroup, Integer appShowStatus);

    /**
     * 20260402-根据关联表单ID查询应用
     *
     * @param tableFormId 表单ID
     * @return 关联该表单的应用列表
     */
    List<AppForm> findByTableFormId(String tableFormId);

    /**
     * 20260402-根据业务流程ID查询应用
     *
     * @param busFlowId 业务流程ID
     * @return 关联该流程的应用列表
     */
    List<AppForm> findByBusFlowId(String busFlowId);

    /**
     * 20260402-查询所有显示状态的应用
     *
     * @return 显示中的应用列表
     */
    List<AppForm> findAllVisible();

    /**
     * 20260402-查询用户最近使用的应用
     *
     * @param userId 用户ID
     * @param limit 返回数量
     * @return 最近使用的应用列表
     */
    List<AppForm> findRecentlyUsed(String userId, int limit);

    // ==================== 统计操作 ====================

    /**
     * 20260402-统计分类下的应用数量
     *
     * @param appGroup 分类ID
     * @return 应用数量
     */
    long countByAppGroup(String appGroup);

    /**
     * 20260402-统计显示状态的应用数量
     *
     * @param appShowStatus 显示状态
     * @return 应用数量
     */
    long countByShowStatus(Integer appShowStatus);

    // ==================== 更新操作 ====================

    /**
     * 20260402-更新显示状态
     *
     * @param id 应用ID
     * @param appShowStatus 显示状态
     * @return true 表示更新成功
     */
    boolean updateShowStatus(String id, Integer appShowStatus);

    /**
     * 20260402-批量更新显示状态
     *
     * @param ids 应用ID列表
     * @param appShowStatus 显示状态
     * @return 更新数量
     */
    int batchUpdateShowStatus(List<String> ids, Integer appShowStatus);

    /**
     * 20260402-更新排序号
     *
     * @param id 应用ID
     * @param sortNo 排序号
     * @return true 表示更新成功
     */
    boolean updateSortNo(String id, Integer sortNo);

    /**
     * 20260402-更新分类
     *
     * @param id 应用ID
     * @param appGroup 新分类ID
     * @return true 表示更新成功
     */
    boolean updateAppGroup(String id, String appGroup);

    /**
     * 20260402-更新业务流程关联
     *
     * @param id 应用ID
     * @param busFlowId 业务流程ID
     * @param busFlowStepId 业务流程步骤ID
     * @return true 表示更新成功
     */
    boolean updateBusFlow(String id, String busFlowId, String busFlowStepId);

    /**
     * 20260402-更新关联表单
     *
     * @param id 应用ID
     * @param tableFormId 表单ID
     * @return true 表示更新成功
     */
    boolean updateTableFormId(String id, String tableFormId);

    // ==================== 快捷应用操作 ====================

    /**
     * 20260402-添加快捷应用
     *
     * @param appId 应用ID
     * @param userId 用户ID
     * @param sort 排序号
     * @return true 表示添加成功
     */
    boolean addQuicklyApp(String appId, String userId, Integer sort);

    /**
     * 20260402-移除快捷应用
     *
     * @param appId 应用ID
     * @param userId 用户ID
     * @return true 表示移除成功
     */
    boolean removeQuicklyApp(String appId, String userId);

    /**
     * 20260402-查询用户的快捷应用
     *
     * @param userId 用户ID
     * @return 快捷应用列表
     */
    List<AppForm> findQuicklyApps(String userId);

    /**
     * 20260402-批量更新快捷应用排序
     *
     * @param userId 用户ID
     * @param appIds 排序后的应用ID列表
     * @return true 表示更新成功
     */
    boolean batchUpdateQuicklyAppSort(String userId, List<String> appIds);
}
