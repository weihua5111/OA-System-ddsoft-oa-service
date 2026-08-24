package org.flowengine.admin.application.business.service;

import org.flowengine.admin.domain.model.business.entity.BusinessConfig;

import java.util.List;

/**
 * 业务配置服务接口（工资/合同/人事/实习）
 */
public interface BusinessConfigService {

    /**
     * 获取所有配置
     */
    List<BusinessConfig> list();

    /**
     * 根据配置类型获取
     */
    List<BusinessConfig> listByType(String configType);

    /**
     * 根据年月查询工资配置
     */
    List<BusinessConfig> listByYearMonth(String configType, String year, String month);

    /**
     * 查询已发布的数据
     */
    List<BusinessConfig> listPublished();

    /**
     * 根据ID获取
     */
    BusinessConfig getById(Long id);

    /**
     * 根据人员名称查询
     */
    List<BusinessConfig> listByPersonnelName(String personnelName);

    /**
     * 保存（新增或更新）
     */
    boolean save(BusinessConfig entity);

    /**
     * 批量保存
     */
    boolean saveBatch(List<BusinessConfig> entities);

    /**
     * 删除
     */
    boolean deleteById(Long id);

    /**
     * 批量删除
     */
    boolean deleteByIds(List<Long> ids);

    /**
     * 发布
     */
    boolean publish(Long id);

    /**
     * 批量发布
     */
    boolean publishBatch(List<Long> ids);
}
