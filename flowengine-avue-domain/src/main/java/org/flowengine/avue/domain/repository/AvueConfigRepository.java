package org.flowengine.avue.domain.repository;

import org.flowengine.avue.domain.model.entity.AvueConfig;
import org.flowengine.domain.model.common.PageResult;

/**
 * Avue 配置仓储接口（DDD Domain 层）
 * <p>
 * 定义 AvueConfig 的持久化操作契约，由 Infrastructure 层实现。
 *
 */
public interface AvueConfigRepository {

    /** 分页查询（按名称模糊匹配 + 状态过滤）——M4 端口纯化：分页口径走全仓唯一 PageResult，不再泄漏 IPage */
    PageResult<AvueConfig> selectPage(int pageNum, int pageSize, String configName, String status);

    /** 根据ID查询 */
    AvueConfig selectById(Long id);

    /** 新增 */
    int insert(AvueConfig entity);

    /**
     * 按版本号条件更新（乐观锁）
     * <p>
     * 取消整实体覆盖式 updateById——过期的编辑会话会把别人刚存的 option 冲掉，
     * 而且全列回写意味着改个名字也要把 option_json 大字段重写一遍。
     *
     * @param patch           待更新字段，null 字段不写库；必须含 id、updateBy、updateTime
     * @param expectedVersion 调用方读取到的版本号；null 表示不做版本校验（兼容未升级调用方）
     * @return 受影响行数；0 表示记录不存在、已删除或版本不匹配
     */
    int updateWithVersion(AvueConfig patch, Integer expectedVersion);

    /** 逻辑删除 */
    int deleteById(Long id);

    /** 批量逻辑删除 */
    int deleteByIds(java.util.List<Long> ids);
}
