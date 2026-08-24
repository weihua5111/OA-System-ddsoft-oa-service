package org.flowengine.admin.application.business.service;

import org.flowengine.admin.domain.model.business.entity.CompanyConfigEntity;

import java.util.List;

/**
 * 公司配置服务接口
 *
 * @author 陈伟华
 */
public interface CompanyConfigService {

    /**
     * 获取所有配置
     */
    List<CompanyConfigEntity> list();

    /**
     * 根据ID获取配置
     */
    CompanyConfigEntity getById(Long id);

    /**
     * 根据名称搜索
     */
    CompanyConfigEntity searchByName(String name);

    /**
     * 保存配置
     */
    boolean save(CompanyConfigEntity entity);

    /**
     * 根据ID删除配置
     */
    boolean deleteById(Long id);
}
