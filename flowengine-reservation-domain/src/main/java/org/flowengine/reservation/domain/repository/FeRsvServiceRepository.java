package org.flowengine.reservation.domain.repository;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.reservation.domain.entity.FeRsvService;

import java.util.List;

/**
 * 服务定义仓储。
 * 20261007-chenweihua：领域层只认这个端口，不认 Mapper。
 * application 层全程依赖注入本接口而非 FeRsvServiceMapper，依赖方向才是单向的。
 */
public interface FeRsvServiceRepository {

    /**
     * 按主键查服务（只查未删除）。
     *
     * @param id 服务主键
     * @return 服务实体，不存在返回 null
     */
    FeRsvService selectById(Long id);

    /**
     * 按服务编码查服务（只查未删除）。
     * 业务侧按 code 调用而非按主键——编码在配置变更时保持稳定，
     * 而主键在多环境部署时不同，配置里存编码才能跨环境通用。
     *
     * @param code 服务编码
     * @return 服务实体，不存在返回 null
     */
    FeRsvService selectByCode(String code);

    /**
     * 列出某场景下所有已发布的服务，供前台选服务用。
     *
     * @param sceneId 场景 ID
     * @return 服务列表，按 sort 升序
     */
    List<FeRsvService> listPublishedByScene(Long sceneId);

    /**
     * 列出某场景下所有服务（不限状态），供后台管理页用。
     *
     * @param sceneId 场景 ID，为空则不限
     * @return 服务列表，按 sort 升序
     */
    List<FeRsvService> listByScene(Long sceneId);

    /**
     * 分页查服务。
     * 实现需排除 content/visibleScope 这类大字段——
     * 列表页只展示名称与状态，全量返回既拖慢查询又白占网络。
     *
     * @param page     分页参数
     * @param sceneId  场景 ID，为空则不限
     * @param bizForm  业务形态，为空则不限
     * @param status   服务状态，为空则不限
     * @param keyword  名称/编码模糊匹配，为空则不限
     * @return 分页结果
     */
    IPage<FeRsvService> selectPage(IPage<FeRsvService> page, Long sceneId, String bizForm,
                                   String status, String keyword);

    /**
     * 新增服务。
     *
     * @param service 服务实体
     * @return 影响行数
     */
    int insert(FeRsvService service);

    /**
     * 整行更新服务。
     *
     * @param service 服务实体，必须带 id
     * @return 影响行数
     */
    int update(FeRsvService service);

    /**
     * 更新服务版本号（乐观锁）。
     * 只在版本被消费掉时调用（如发布时冻结配置），不做整行更新以避免覆盖并发修改。
     *
     * @param id      服务主键
     * @param version 期望的当前版本
     * @return 影响行数，0 表示版本已被他人改动
     */
    int bumpVersion(Long id, Integer version);

    /**
     * 逻辑删除服务。显式 set del_flag='1' 而非依赖 @TableLogic，
     * 理由见 FeRsvService#delFlag 注释。
     *
     * @param id 服务主键
     * @return 影响行数，带 del_flag='0' 谓词避免重复删除时静默成功
     */
    int deleteById(Long id);

    /**
     * 编码是否已被占用。
     *
     * @param code           待校验的服务编码
     * @param excludeId 校验修改时排除自身主键，新增传 null
     * @return true=已存在
     */
    boolean existsByCode(String code, Long excludeId);

    /**
     * 该服务下是否还有未删除的规则或时段数据。
     * 删除前必须校验：有子数据时直接删会留下指向空服务的孤儿规则，
     * 用户预约时命中这些规则会得到难以理解的错误。
     *
     * @param serviceId 服务主键
     * @return true=存在子数据
     */
    boolean hasChildConfig(Long serviceId);
}
