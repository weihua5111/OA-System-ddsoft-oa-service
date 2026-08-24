package org.flowengine.admin.application.business.special.service;

import org.flowengine.admin.application.business.special.dto.SpecialClassifySaveDTO;
import org.flowengine.admin.domain.model.business.special.entity.SpecialClassifyPO;

import java.util.List;

/**
 * 专题分类 Service 接口
 *
 * @author 陈伟华
 */
public interface SpecialClassifyService {

    /**
     * 获取所有启用的专题分类
     */
    List<SpecialClassifyPO> listEnabled();

    /**
     * 获取所有专题分类
     */
    List<SpecialClassifyPO> listAll();

    /**
     * 根据专题类型获取分类
     */
    List<SpecialClassifyPO> listBySpecialType(String specialType);

    /**
     * 根据ID获取分类
     */
    SpecialClassifyPO getById(String id);

    /**
     * 根据分类编码获取分类
     */
    SpecialClassifyPO getByCode(String code);

    /**
     * 保存分类（新增或更新）
     */
    boolean save(SpecialClassifySaveDTO dto);

    /**
     * 删除分类
     */
    boolean delete(String id);

    /**
     * 批量删除分类
     */
    boolean deleteBatch(List<String> ids);

    /**
     * 更新分类状态
     */
    boolean updateStatus(String id, String status);
}
