package org.flowengine.home.domain.repository;

import org.flowengine.home.domain.model.home.aggregate.HomePanel;

import java.util.List;

/**
 * 首页面板仓储接口（领域层端口）。
 *
 * <p>应用层仅依赖此接口获取/写入 {@link HomePanel} 聚合根，
 * 由基础设施层 {@code HomePanelRepositoryImpl} 提供 MyBatis-Plus 实现。
 *
 * @author 陈伟华
 * @since 2026-09-03
 */
public interface HomePanelRepository {

    /** 按用户 ID 查该用户与全局的所有面板（默认优先） */
    List<HomePanel> findByUserId(String userId);

    /** 取系统全局默认面板 */
    HomePanel findDefaultPanel();

    /** 按编码查面板：先用户级，回退全局默认 */
    HomePanel findByPanelCode(String panelCode, String userId);

    /** 写入；返回持久化后的聚合根（包含回填 ID/时间戳） */
    HomePanel save(HomePanel panel);

    /** 逻辑删除指定用户的某块面板；返回影响行数 */
    int delete(Long panelId, String userId);

    /**
     * 把目标面板置为该用户的默认，同时把该用户其他面板的 is_default 置 '0'。
     * 实现采用单语句多 UPDATE。
     */
    int setDefault(Long panelId, String userId);
}
