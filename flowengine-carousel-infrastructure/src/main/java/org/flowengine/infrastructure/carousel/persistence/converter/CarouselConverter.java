package org.flowengine.infrastructure.carousel.persistence.converter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import org.flowengine.domain.model.carousel.entity.Carousel;
import org.flowengine.infrastructure.carousel.persistence.CarouselPO;

/** Carousel 领域实体 ↔ 持久化对象转换器（M4 carousel 批：字段集差分=0，含 imageCount 统计位与 updateTime/null 语义）。 */
public final class CarouselConverter {

    private CarouselConverter() {
    }

    public static Carousel toDomain(CarouselPO po) {
        if (po == null) {
            return null;
        }
        Carousel entity = new Carousel();
        entity.setId(po.getId());
        entity.setName(po.getName());
        entity.setStyleId(po.getStyleId());
        entity.setGridColumns(po.getGridColumns());
        entity.setAutoPlay(po.getAutoPlay());
        entity.setDisplayTime(po.getDisplayTime());
        entity.setTransitionSpeed(po.getTransitionSpeed());
        entity.setStatus(po.getStatus());
        entity.setSortOrder(po.getSortOrder());
        entity.setRemark(po.getRemark());
        entity.setImageCount(po.getImageCount());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantCode(po.getTenantCode());
        return entity;
    }

    public static CarouselPO toPO(Carousel entity) {
        if (entity == null) {
            return null;
        }
        CarouselPO po = new CarouselPO();
        po.setId(entity.getId());
        po.setName(entity.getName());
        po.setStyleId(entity.getStyleId());
        po.setGridColumns(entity.getGridColumns());
        po.setAutoPlay(entity.getAutoPlay());
        po.setDisplayTime(entity.getDisplayTime());
        po.setTransitionSpeed(entity.getTransitionSpeed());
        po.setStatus(entity.getStatus());
        po.setSortOrder(entity.getSortOrder());
        po.setRemark(entity.getRemark());
        po.setImageCount(entity.getImageCount());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantCode(entity.getTenantCode());
        return po;
    }

    /** 落库回填：主键 AUTO 回填与填充策略原先直接作用于实体实例，重挂钩 PO 后逐字段回填保持「save 后即读 id」语义。 */
    public static void copyBackToDomain(CarouselPO po, Carousel entity) {
        if (po == null || entity == null) {
            return;
        }
        entity.setId(po.getId());
        entity.setName(po.getName());
        entity.setStyleId(po.getStyleId());
        entity.setGridColumns(po.getGridColumns());
        entity.setAutoPlay(po.getAutoPlay());
        entity.setDisplayTime(po.getDisplayTime());
        entity.setTransitionSpeed(po.getTransitionSpeed());
        entity.setStatus(po.getStatus());
        entity.setSortOrder(po.getSortOrder());
        entity.setRemark(po.getRemark());
        entity.setImageCount(po.getImageCount());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantCode(po.getTenantCode());
    }

    /** 列表转换保持可变 ArrayList，null 列表返回空列表。 */
    public static List<Carousel> toDomainList(List<CarouselPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(CarouselConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
