package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.step.ShareStepConfig;

import java.util.List;
import java.util.Optional;

/**
 * 共享步骤配置仓储接口（DDD 端口）
 * <p>
 * 封装 fe_share_step_config 表的读写操作，应用层通过此接口访问共享配置，
 * 不直接依赖 Mapper/PO。
 * <p>
 * 查询过滤条件全部由 infrastructure 侧决定，端口不再重复表达。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
public interface ShareStepConfigRepository {

    /**
     * 新增共享配置
     * <p>
     * 由 MP ASSIGN_ID 生成主键并回填后返回，调用方 {@code saveShareConfig} 依赖
     * 拿回 {@code id} 作为接口返回值，因此必须返回带 id 的实体。
     *
     * @param config 共享配置
     * @return 插入后的配置（含回填的主键 id）
     */
    ShareStepConfig save(ShareStepConfig config);

    /**
     * 根据主键查询单条
     *
     * @param id 配置ID
     * @return 共享配置，不存在时返回空
     */
    Optional<ShareStepConfig> findById(Long id);

    /**
     * 整条更新共享配置
     * <p>
     * 语义为 updateById 的"先查出来改几个字段再整体写回"：
     * {@code updateShareConfig} 与软删 {@code deleteShareConfig} 都依赖该整条回写，
     * 不允许在此收敛成只更新部分列，否则写库范围会变化。
     *
     * @param config 共享配置（须带 id）
     */
    void update(ShareStepConfig config);

    /**
     * 根据流程定义ID查询共享配置列表
     *
     * @param procId 流程定义ID
     * @return 共享配置列表
     */
    List<ShareStepConfig> findByProcId(String procId);

    /**
     * 根据用户ID查询共享配置列表
     *
     * @param userId 用户ID
     * @return 共享配置列表
     */
    List<ShareStepConfig> findByUserId(Long userId);

    /**
     * 查询公开的共享配置列表
     *
     * @return 公开共享配置列表
     */
    List<ShareStepConfig> findPublicConfigs();
}
