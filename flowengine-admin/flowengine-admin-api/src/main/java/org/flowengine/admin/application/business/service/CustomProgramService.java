package org.flowengine.admin.application.business.service;

import org.flowengine.admin.domain.model.business.entity.CustomProgram;

import java.util.List;

/**
 * 自定义应用服务接口
 */
public interface CustomProgramService {

    /**
     * 获取所有自定义应用
     */
    List<CustomProgram> list();

    /**
     * 获取可见的应用
     */
    List<CustomProgram> listVisible();

    /**
     * 根据应用类型获取
     */
    List<CustomProgram> listByType(String appType);

    /**
     * 根据应用分组获取
     */
    List<CustomProgram> listByGroup(String groupName);

    /**
     * 根据ID获取
     */
    CustomProgram getById(Long id);

    /**
     * 根据编码获取
     */
    CustomProgram getByCode(String code);

    /**
     * 保存（新增或更新）
     */
    boolean save(CustomProgram entity);

    /**
     * 删除
     */
    boolean deleteById(Long id);
}
