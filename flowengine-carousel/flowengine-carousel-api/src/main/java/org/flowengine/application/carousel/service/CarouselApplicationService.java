package org.flowengine.application.carousel.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.carousel.dto.*;
import org.flowengine.domain.model.carousel.entity.Carousel;
import org.flowengine.domain.model.carousel.entity.CarouselImage;
import org.flowengine.domain.model.carousel.repository.CarouselRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 20260328-陈伟华-轮播图应用服务
 * 封装轮播图相关的业务用例
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CarouselApplicationService {

    private final CarouselRepository repository;

    // ==================== 轮播图基础操作 ====================

    /**
     * 20260328-陈伟华-查询轮播图列表
     */
    public List<CarouselListVO> findList(String name, Integer status) {
        Carousel query = new Carousel();
        query.setName(name);
        query.setStatus(status);
        return repository.findListWithImageCount(query).stream()
                .map(this::convertToListVO)
                .toList();
    }

    /**
     * 20260328-陈伟华-查询轮播图详情
     */
    public CarouselVO getDetail(Long id) {
        Optional<Carousel> carouselOpt = repository.findById(id);
        if (carouselOpt.isEmpty()) {
            return null;
        }
        Carousel carousel = carouselOpt.get();
        CarouselVO vo = convertToVO(carousel);
        // 查询图片列表
        List<CarouselImage> images = repository.findImagesByCarouselId(id);
        vo.setImages(images.stream().map(this::convertImageToVO).toList());
        return vo;
    }

    /**
     * 20260328-陈伟华-新建轮播图
     */
    @Transactional
    public Long add(CarouselAddDTO dto, String userId) {
        Carousel carousel = Carousel.create(dto.getName(), dto.getStyleId());
        carousel.setGridColumns(dto.getGridColumns());
        carousel.setAutoPlay(dto.getAutoPlay());
        carousel.setDisplayTime(dto.getDisplayTime());
        carousel.setTransitionSpeed(dto.getTransitionSpeed());
        carousel.setRemark(dto.getRemark());
        carousel.setCreateBy(userId);
        carousel.setCreateTime(LocalDateTime.now());
        Carousel saved = repository.save(carousel);
        return saved.getId();
    }

    /**
     * 20260328-陈伟华-更新轮播图
     */
    @Transactional
    public boolean update(CarouselUpdateDTO dto, String userId) {
        Optional<Carousel> carouselOpt = repository.findById(dto.getId());
        if (carouselOpt.isEmpty()) {
            return false;
        }
        Carousel carousel = carouselOpt.get();
        carousel.updateBasicInfo(dto.getName(), dto.getStyleId(), dto.getGridColumns(),
                dto.getAutoPlay(), dto.getDisplayTime(), dto.getTransitionSpeed());
        if (dto.getStatus() != null) {
            carousel.updateStatus(dto.getStatus());
        }
        if (dto.getRemark() != null) {
            carousel.setRemark(dto.getRemark());
        }
        carousel.setUpdateBy(userId);
        carousel.setUpdateTime(LocalDateTime.now());
        repository.update(carousel);
        return true;
    }

    /**
     * 20260328-陈伟华-删除轮播图
     */
    @Transactional
    public boolean deleteById(Long id) {
        return repository.deleteById(id);
    }

    /**
     * 20260328-陈伟华-更新轮播图状态
     */
    @Transactional
    public boolean updateStatus(Long id, Integer status) {
        return repository.updateStatus(id, status) > 0;
    }

    // ==================== 轮播图图片操作 ====================

    /**
     * 20260328-陈伟华-添加图片到轮播图
     */
    @Transactional
    public Long addImage(CarouselImageAddDTO dto, String userId) {
        // 提前校验父记录，避免仅依赖数据库外键产生难以理解的约束异常。
        if (repository.findById(dto.getCarouselId()).isEmpty()) {
            throw new IllegalArgumentException("轮播图不存在");
        }
        CarouselImage image = CarouselImage.create(dto.getCarouselId(), dto.getImageUrl());
        image.setDescription(dto.getDescription());
        image.setShowDescription(dto.getShowDescription());
        image.setLinkUrl(dto.getLinkUrl());
        image.setOpenMode(dto.getOpenMode());
        image.setSortOrder(dto.getSortOrder());
        image.setCreateBy(userId);
        image.setCreateTime(LocalDateTime.now());
        CarouselImage saved = repository.saveImage(image);
        return saved.getId();
    }

    /**
     * 20260328-陈伟华-更新图片信息
     */
    @Transactional
    public boolean updateImage(CarouselImageUpdateDTO dto, String userId) {
        Optional<CarouselImage> imageOpt = repository.findImageById(dto.getId());
        if (imageOpt.isEmpty()) {
            return false;
        }
        CarouselImage image = imageOpt.get();
        image.updateInfo(dto.getImageUrl(), dto.getDescription(), dto.getShowDescription(),
                dto.getLinkUrl(), dto.getOpenMode());
        if (dto.getSortOrder() != null) {
            image.updateSortOrder(dto.getSortOrder());
        }
        if (dto.getStatus() != null) {
            image.updateStatus(dto.getStatus());
        }
        image.setUpdateBy(userId);
        image.setUpdateTime(LocalDateTime.now());
        repository.updateImage(image);
        return true;
    }

    /**
     * 20260328-陈伟华-删除图片
     */
    @Transactional
    public boolean deleteImage(Long id) {
        return repository.deleteImageById(id);
    }

    /**
     * 20260328-陈伟华-批量更新图片排序
     */
    @Transactional
    public boolean sortImages(Long carouselId, List<Long> imageIds) {
        if (repository.findById(carouselId).isEmpty()) {
            return false;
        }
        for (int i = 0; i < imageIds.size(); i++) {
            Long imageId = imageIds.get(i);
            CarouselImage image = repository.findImageById(imageId)
                    .orElseThrow(() -> new IllegalArgumentException("图片不存在: " + imageId));
            // 防止篡改请求把其他轮播图的图片移动到当前轮播图的排序序列中。
            if (!carouselId.equals(image.getCarouselId())) {
                throw new IllegalArgumentException("图片不属于当前轮播图: " + imageId);
            }
            image.updateSortOrder(i);
            image.setUpdateTime(LocalDateTime.now());
            repository.updateImage(image);
        }
        return true;
    }

    // ==================== 转换方法 ====================

    private CarouselListVO convertToListVO(Carousel carousel) {
        CarouselListVO vo = new CarouselListVO();
        vo.setId(carousel.getId());
        vo.setName(carousel.getName());
        vo.setStyleId(carousel.getStyleId());
        vo.setStatus(carousel.getStatus());
        vo.setSortOrder(carousel.getSortOrder());
        vo.setImageCount(carousel.getImageCount());
        return vo;
    }

    private CarouselVO convertToVO(Carousel carousel) {
        CarouselVO vo = new CarouselVO();
        vo.setId(carousel.getId());
        vo.setName(carousel.getName());
        vo.setStyleId(carousel.getStyleId());
        vo.setGridColumns(carousel.getGridColumns());
        vo.setAutoPlay(carousel.getAutoPlay());
        vo.setDisplayTime(carousel.getDisplayTime());
        vo.setTransitionSpeed(carousel.getTransitionSpeed());
        vo.setStatus(carousel.getStatus());
        vo.setSortOrder(carousel.getSortOrder());
        vo.setRemark(carousel.getRemark());
        vo.setCreateBy(carousel.getCreateBy());
        vo.setCreateTime(carousel.getCreateTime());
        vo.setUpdateBy(carousel.getUpdateBy());
        vo.setUpdateTime(carousel.getUpdateTime());
        return vo;
    }

    private CarouselImageVO convertImageToVO(CarouselImage image) {
        CarouselImageVO vo = new CarouselImageVO();
        vo.setId(image.getId());
        vo.setCarouselId(image.getCarouselId());
        vo.setImageUrl(image.getImageUrl());
        vo.setDescription(image.getDescription());
        vo.setShowDescription(image.getShowDescription());
        vo.setLinkUrl(image.getLinkUrl());
        vo.setOpenMode(image.getOpenMode());
        vo.setSortOrder(image.getSortOrder());
        vo.setStatus(image.getStatus());
        vo.setCreateBy(image.getCreateBy());
        vo.setCreateTime(image.getCreateTime());
        vo.setUpdateBy(image.getUpdateBy());
        vo.setUpdateTime(image.getUpdateTime());
        return vo;
    }
}
