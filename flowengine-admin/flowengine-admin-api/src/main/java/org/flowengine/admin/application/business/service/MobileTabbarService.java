package org.flowengine.admin.application.business.service;

import org.flowengine.admin.domain.model.business.entity.MobileTabbar;

import java.util.List;

/**
 * 移动端TabBar配置服务接口
 */
public interface MobileTabbarService {

    /**
     * 获取所有配置
     */
    List<MobileTabbar> list();

    /**
     * 查询已启用的配置
     */
    List<MobileTabbar> listEnabled();

    /**
     * 根据ID获取
     */
    MobileTabbar getById(Long id);

    /**
     * 根据用户ID获取生效配置
     */
    MobileTabbar getByUserId(String userId);

    /**
     * 保存（新增或更新）
     */
    boolean save(MobileTabbar entity);

    /**
     * 删除
     */
    boolean deleteById(Long id);

    /**
     * 启用
     */
    boolean enable(Long id);

    /**
     * 禁用
     */
    boolean disable(Long id);

    /**
     * 添加TabBar按钮
     */
    boolean addTabBarButton(Long id, MobileTabbar.TabBarButton button);

    /**
     * 更新TabBar按钮
     */
    boolean updateTabBarButton(Long id, MobileTabbar.TabBarButton button);

    /**
     * 删除TabBar按钮
     */
    boolean deleteTabBarButton(Long id, String buttonId);

    /**
     * 添加自定义按钮
     */
    boolean addCustomButton(Long id, MobileTabbar.CustomButton button);

    /**
     * 删除自定义按钮
     */
    boolean deleteCustomButton(Long id, String buttonId);
}
