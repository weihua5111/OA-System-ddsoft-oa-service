package org.flowengine.admin.application.business.special.service;

import org.flowengine.admin.application.business.special.dto.SpecialBannerSaveDTO;
import org.flowengine.admin.domain.model.business.special.entity.SpecialBannerPO;

import java.util.List;

/**
 * 专题轮播图 Service 接口
 *
 * @author 陈伟华
 */
public interface SpecialBannerService {

    /**
     * 获取首页轮播图列表
     */
    List<SpecialBannerPO> listIndexBanners();

    /**
     * 获取指定位置的轮播图列表
     */
    List<SpecialBannerPO> listByPosition(String position);

    /**
     * 获取所有轮播图（管理端）
     */
    List<SpecialBannerPO> listAll(String position);

    /**
     * 根据ID获取轮播图
     */
    SpecialBannerPO getById(String id);

    /**
     * 保存轮播图（新增或更新）
     */
    boolean save(SpecialBannerSaveDTO dto);

    /**
     * 删除轮播图
     */
    boolean delete(String id);

    /**
     * 批量删除轮播图
     */
    boolean deleteBatch(List<String> ids);

    /**
     * 更新轮播图状态
     */
    boolean updateStatus(String id, String status);

    /**
     * 更新轮播图排序
     */
    boolean updateSortOrder(String id, Integer sortOrder);
}
