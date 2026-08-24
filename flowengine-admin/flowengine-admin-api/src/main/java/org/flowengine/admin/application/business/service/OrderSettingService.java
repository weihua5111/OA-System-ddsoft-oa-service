package org.flowengine.admin.application.business.service;

import org.flowengine.admin.domain.model.business.entity.OrderSettingEntity;

import java.util.List;

/**
 * 订单设置应用服务接口
 *
 * @author ChenWeihua
 */
public interface OrderSettingService {

    /**
     * 获取所有订单设置列表
     */
    List<OrderSettingEntity> list();

    /**
     * 获取所有启用的订单设置列表
     */
    List<OrderSettingEntity> listEnabled();

    /**
     * 根据ID获取订单设置
     */
    OrderSettingEntity getById(Long id);

    /**
     * 根据ID删除订单设置
     */
    boolean deleteById(Long id);

    /**
     * 获取当前租户的订单设置
     */
    OrderSettingEntity get();

    /**
     * 获取指定租户的订单设置
     */
    OrderSettingEntity get(Long tenantId);

    /**
     * 保存订单设置
     */
    boolean save(OrderSettingEntity entity);
}
