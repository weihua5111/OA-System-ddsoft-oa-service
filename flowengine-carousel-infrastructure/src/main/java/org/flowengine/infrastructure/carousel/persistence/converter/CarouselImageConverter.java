package org.flowengine.infrastructure.carousel.persistence.converter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import org.flowengine.domain.model.carousel.entity.CarouselImage;
import org.flowengine.infrastructure.carousel.persistence.CarouselImagePO;

/** CarouselImage 领域实体 ↔ 持久化对象转换器（M4 carousel 批：字段集差分=0，含 applySortOrder/requireBelongsTo 所需全字段）。 */
public final class CarouselImageConverter {

    private CarouselImageConverter() {
    }

    public static CarouselImage toDomain(CarouselImagePO po) {
        if (po == null) {
            return null;
        }
        CarouselImage entity = new CarouselImage();
        entity.setId(po.getId());
        entity.setCarouselId(po.getCarouselId());
        entity.setImageUrl(po.getImageUrl());
        entity.setDescription(po.getDescription());
        entity.setShowDescription(po.getShowDescription());
        entity.setLinkUrl(po.getLinkUrl());
        entity.setOpenMode(po.getOpenMode());
        entity.setSortOrder(po.getSortOrder());
        entity.setStatus(po.getStatus());
        entity.setRemark(po.getRemark());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantCode(po.getTenantCode());
        return entity;
    }

    public static CarouselImagePO toPO(CarouselImage entity) {
        if (entity == null) {
            return null;
        }
        CarouselImagePO po = new CarouselImagePO();
        po.setId(entity.getId());
        po.setCarouselId(entity.getCarouselId());
        po.setImageUrl(entity.getImageUrl());
        po.setDescription(entity.getDescription());
        po.setShowDescription(entity.getShowDescription());
        po.setLinkUrl(entity.getLinkUrl());
        po.setOpenMode(entity.getOpenMode());
        po.setSortOrder(entity.getSortOrder());
        po.setStatus(entity.getStatus());
        po.setRemark(entity.getRemark());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantCode(entity.getTenantCode());
        return po;
    }

    /** 落库回填：保持纯化前「MP 直接写实体」的主键回填与填充策略语义，调用方 saveImage 后即读 id。 */
    public static void copyBackToDomain(CarouselImagePO po, CarouselImage entity) {
        if (po == null || entity == null) {
            return;
        }
        entity.setId(po.getId());
        entity.setCarouselId(po.getCarouselId());
        entity.setImageUrl(po.getImageUrl());
        entity.setDescription(po.getDescription());
        entity.setShowDescription(po.getShowDescription());
        entity.setLinkUrl(po.getLinkUrl());
        entity.setOpenMode(po.getOpenMode());
        entity.setSortOrder(po.getSortOrder());
        entity.setStatus(po.getStatus());
        entity.setRemark(po.getRemark());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantCode(po.getTenantCode());
    }

    /** 列表转换保持可变 ArrayList（排序用例对返回列表现场遍历改写），null 列表返回空列表。 */
    public static List<CarouselImage> toDomainList(List<CarouselImagePO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(CarouselImageConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
