package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.portal.DesktopConfig;

import java.util.List;
import java.util.Optional;

/**
 * 桌面配置仓储接口（DDD 端口）
 * <p>
 * 封装 fe_desktop_config 表的读写操作，应用层通过此接口访问桌面配置，不直接依赖 Mapper/PO。
 * <p>
 * 可见性过滤（{@code status = 1}、{@code is_default = 1}、{@code user_id IS NULL}）与排序
 * 完全由 infrastructure 侧决定，端口不再重复表达。
 * <p>
 * 20261013-A0-2 lane A：方法按 DesktopConfigApplicationService 的实际用法逐个长出，不增不减。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
public interface DesktopConfigRepository {

    /**
     * 新增一条桌面配置
     * <p>
     * id 由 MP ASSIGN_ID 生成并回填，故返回保存后的领域模型（含 id），
     * 与 Mapper#insert 的"回填到入参"语义等价且更显式。
     *
     * @param config 待新增的配置（id 应为 null）
     * @return 保存后的配置（含回填的主键 id）
     */
    DesktopConfig insert(DesktopConfig config);

    /**
     * 按主键整条更新
     *
     * @param config 待更新的配置
     * @return 影响行数
     */
    int updateById(DesktopConfig config);

    /**
     * 按主键物理删除
     * <p>
     * 原 DesktopConfigApplicationService#deleteConfig 直接丢弃 Mapper 的 int 返回值，
     * 端口保留 int（影响行数）以与 Mapper 语义一致，未擅自收敛为 void/boolean。
     *
     * @param id 主键
     * @return 影响行数
     */
    int deleteById(Long id);

    /**
     * 根据ID和用户ID查询单条（含公共配置：user_id = #{userId} OR user_id IS NULL）
     *
     * @param id     主键
     * @param userId 用户ID
     * @return 配置，不存在时返回空
     */
    Optional<DesktopConfig> findByIdAndUserId(Long id, String userId);

    /**
     * 查询用户指定类型且启用的配置列表（按 sort_order 升序）
     *
     * @param userId     用户ID
     * @param configType 配置类型
     * @return 配置列表
     */
    List<DesktopConfig> findByUserIdAndType(String userId, Integer configType);

    /**
     * 查询用户指定类型的默认配置（is_default = 1 且启用，LIMIT 1）
     *
     * @param userId     用户ID
     * @param configType 配置类型
     * @return 默认配置，不存在时返回空
     */
    Optional<DesktopConfig> findDefaultByUserIdAndType(String userId, Integer configType);

    /**
     * 查询指定类型的公共配置列表（user_id IS NULL 且启用，按 sort_order 升序）
     *
     * @param configType 配置类型
     * @return 配置列表
     */
    List<DesktopConfig> findPublicByType(Integer configType);

    /**
     * 取消用户指定类型下的默认配置（is_default 置 0）
     *
     * @param userId     用户ID
     * @param configType 配置类型
     * @return 影响行数
     */
    int clearDefaultByUserIdAndType(String userId, Integer configType);
}
