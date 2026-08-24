package org.flowengine.admin.application.business.service;

import org.flowengine.admin.domain.model.business.entity.PaymentConfigEntity;

import java.util.List;

/**
 * 支付配置服务接口
 *
 * @author 陈伟华
 */
public interface PaymentConfigService {

    /**
     * 获取所有配置
     */
    List<PaymentConfigEntity> list();

    /**
     * 根据ID获取配置
     */
    PaymentConfigEntity getById(Long id);

    /**
     * 保存配置
     */
    boolean save(PaymentConfigEntity entity);

    /**
     * 根据ID删除配置
     */
    boolean deleteById(Long id);
}
