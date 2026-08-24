package org.flowengine.admin.application.business.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.admin.application.dto.CarouselPageDTO;
import org.flowengine.admin.application.vo.PageVO;
import org.flowengine.admin.domain.model.business.entity.CarouselEntity;

import java.util.List;

/**
 * 轮播图服务接口
 *
 * @author 陈伟华
 */
public interface CarouselService {

    /**
     * 分页查询
     */
    PageVO<CarouselEntity> page(CarouselPageDTO dto);

    /**
     * 获取所有轮播图
     */
    List<CarouselEntity> listAll();

    /**
     * 获取已启用的轮播图
     */
    List<CarouselEntity> listEnabled();

    /**
     * 根据类型获取轮播图
     */
    List<CarouselEntity> listByType(String type);

    /**
     * 根据类型获取已启用的轮播图
     */
    List<CarouselEntity> listEnabledByType(String type);

    /**
     * 根据ID获取轮播图
     */
    CarouselEntity getById(Long id);

    /**
     * 保存轮播图（新增或更新）
     */
    void saveCarousel(Object dto);

    /**
     * 删除轮播图
     */
    boolean deleteCarousel(Long id);

    /**
     * 批量删除轮播图
     */
    boolean deleteBatch(List<Long> ids);

    /**
     * 启用轮播图
     */
    boolean enable(Long id);

    /**
     * 禁用轮播图
     */
    boolean disable(Long id);

    /**
     * 切换状态
     */
    boolean toggleStatus(Long id);

    /**
     * 更新排序
     */
    boolean updateSort(Long id, Integer sort);

    /**
     * 批量更新排序
     */
    boolean batchUpdateSort(List<Long> ids);

    /**
     * 导出轮播图
     */
    CarouselEntity export(Long id);

    /**
     * 导入轮播图
     */
    CarouselEntity importCarousel(CarouselEntity carousel);
}
