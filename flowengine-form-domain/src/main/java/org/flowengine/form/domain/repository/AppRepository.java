package org.flowengine.form.domain.repository;

import org.flowengine.form.domain.model.aggregate.App;
import java.util.List;
import java.util.Optional;

/**
 * 应用仓储接口
 * <p>
 * DDD 领域层定义的仓储接口，由基础设施层（Infrastructure）实现。
 *
 * @author 陈伟华
 */
public interface AppRepository {

    /**
     * 根据ID查询
     */
    Optional<App> findById(String id);

    /**
     * 根据UUID查询
     */
    Optional<App> findByUuid(String uuid);

    /**
     * 根据ID列表查询
     */
    List<App> findByIds(List<String> ids);

    /**
     * 根据分类ID查询应用列表
     */
    List<App> findByGroupId(String groupId);

    /**
     * 根据分类ID列表查询应用列表
     */
    List<App> findByGroupIds(List<String> groupIds);

    /**
     * 查询所有应用（带排序）
     */
    List<App> findAllOrderBy(String order);

    /**
     * 根据条件查询应用
     */
    List<App> findByCondition(String appName, String appGroup,
                              Integer appShowStatus, String order);

    /**
     * 分页查询应用
     */
    List<App> findPage(String appName, String appGroup, Integer appShowStatus,
                       String appType, String appIndustry, String option,
                       String ranking, String boutique, String recommend,
                       String order, int offset, int limit);

    /**
     * 统计符合条件的应用数量
     */
    long countByCondition(String appName, String appGroup, Integer appShowStatus,
                          String appType, String appIndustry, String option,
                          String ranking, String boutique, String recommend);

    /**
     * 根据分类ID统计应用数量
     */
    long countByGroupId(String groupId);

    /**
     * 保存（新增或更新）
     */
    App save(App app);

    /**
     * 根据ID删除
     */
    void deleteById(String id);
}
