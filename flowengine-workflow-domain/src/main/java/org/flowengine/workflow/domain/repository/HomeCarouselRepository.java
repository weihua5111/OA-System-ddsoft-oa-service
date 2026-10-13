package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.portal.HomeCarousel;

import java.util.List;
import java.util.Optional;

/**
 * 首页轮播图仓储接口（DDD 端口）
 * <p>
 * 封装 fe_home_carousel 表的读写操作，应用层通过此接口访问轮播图数据，不直接依赖 Mapper/PO。
 * <p>
 * 逻辑删除可见性（{@code del_flag = 0}）与排序完全由 infrastructure 侧决定，端口不再重复表达。
 * <p>
 * 20261013-A0-2 lane A：方法按 HomeCarouselApplicationService 的实际用法逐个长出，不增不减。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
public interface HomeCarouselRepository {

    /**
     * 新增一条轮播图
     * <p>
     * id 由 MP ASSIGN_ID 生成并回填，故返回保存后的领域模型（含 id），
     * 与 Mapper#insert 的"回填到入参"语义等价且更显式。
     *
     * @param carousel 待新增的轮播图（id 应为 null）
     * @return 保存后的轮播图（含回填的主键 id）
     */
    HomeCarousel insert(HomeCarousel carousel);

    /**
     * 按主键整条更新（逻辑删除与状态切换也走这里，与既有行为一致）
     *
     * @param carousel 待更新的轮播图
     * @return 影响行数
     */
    int updateById(HomeCarousel carousel);

    /**
     * 根据ID查询未删除的轮播图
     *
     * @param id 主键
     * @return 轮播图，不存在时返回空
     */
    Optional<HomeCarousel> findById(Long id);

    /**
     * 查询已启用的轮播图列表（未删除且 status = 1，按 sort_order 升序）
     *
     * @return 轮播图列表
     */
    List<HomeCarousel> findActiveList();

    /**
     * 查询所有未删除的轮播图列表（含已禁用的，按 sort_order 升序）
     *
     * @return 轮播图列表
     */
    List<HomeCarousel> findAllList();
}
