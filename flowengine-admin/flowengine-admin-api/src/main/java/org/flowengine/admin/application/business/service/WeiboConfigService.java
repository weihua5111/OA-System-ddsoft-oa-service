package org.flowengine.admin.application.business.service;

import org.flowengine.admin.domain.model.business.entity.WeiboConfigEntity;

import java.util.List;

/**
 * 微博配置服务接口
 *
 * @author 陈伟华
 */
public interface WeiboConfigService {

    /**
     * 获取所有配置
     */
    List<WeiboConfigEntity> list();

    /**
     * 根据ID获取配置
     */
    WeiboConfigEntity getById(Long id);

    /**
     * 保存配置
     */
    boolean save(WeiboConfigEntity entity);

    /**
     * 根据ID删除配置
     */
    boolean deleteById(Long id);
}
