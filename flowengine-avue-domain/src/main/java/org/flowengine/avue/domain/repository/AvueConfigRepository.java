package org.flowengine.avue.domain.repository;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.avue.domain.model.entity.AvueConfig;

/**
 * Avue 配置仓储接口（DDD Domain 层）
 * <p>
 * 定义 AvueConfig 的持久化操作契约，由 Infrastructure 层实现。
 *
 * @author FlowEngine Team
 */
public interface AvueConfigRepository {

    /** 分页查询（按名称模糊匹配 + 状态过滤） */
    IPage<AvueConfig> selectPage(IPage<AvueConfig> page, String configName, String status);

    /** 根据ID查询 */
    AvueConfig selectById(Long id);

    /** 新增 */
    int insert(AvueConfig entity);

    /** 更新 */
    int updateById(AvueConfig entity);

    /** 逻辑删除 */
    int deleteById(Long id);

    /** 批量逻辑删除 */
    int deleteByIds(java.util.List<Long> ids);
}
