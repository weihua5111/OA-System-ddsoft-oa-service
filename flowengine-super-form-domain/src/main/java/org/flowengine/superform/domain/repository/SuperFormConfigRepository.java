package org.flowengine.superform.domain.repository;

import org.flowengine.domain.model.common.PageResult;
import org.flowengine.superform.domain.model.entity.SuperFormConfig;

import java.util.List;

/**
 * 超级表单配置仓储接口（DDD Domain 层）
 * <p>
 * 定义 SuperFormConfig 的持久化操作契约，由 Infrastructure 层实现。
 *
 * 新增超级表单配置模块仓储接口。
 */
public interface SuperFormConfigRepository {

    /** 分页查询（按名称模糊匹配 + 状态过滤）——M4 端口纯化：PageResult 口径，不再泄漏 IPage */
    PageResult<SuperFormConfig> selectPage(int pageNum, int pageSize, String configName, String status);

    /** 根据ID查询 */
    SuperFormConfig selectById(Long id);

    /**
     * 批量根据ID查询
     * <p>
     * 列表页要回填每行所属配置名称，配置可能跨多个——一次批量取回，
     * 不做逐行查询。
     */
    List<SuperFormConfig> selectByIds(List<Long> ids);

    /** 新增 */
    int insert(SuperFormConfig entity);

    /** 更新 */
    int updateById(SuperFormConfig entity);

    /** 逻辑删除 */
    int deleteById(Long id);

    /** 批量逻辑删除 */
    int deleteByIds(List<Long> ids);
}
