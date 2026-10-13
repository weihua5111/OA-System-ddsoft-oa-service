package org.flowengine.workflow.application.portal.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.portal.dto.HomeCarouselDTO;
import org.flowengine.workflow.domain.model.portal.HomeCarousel;
import org.flowengine.workflow.domain.repository.HomeCarouselRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 首页轮播图应用服务
 */
@Service
@RequiredArgsConstructor
public class HomeCarouselApplicationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(HomeCarouselApplicationService.class);

    private final HomeCarouselRepository carouselRepository;

    /**
     * 获取已启用的轮播图列表（公开接口）
     */
    public List<HomeCarouselDTO> getActiveCarousels() {
        log.info("获取已启用的轮播图列表");
        return carouselRepository.findActiveList().stream()
            .map(this::toDTO)
            .collect(Collectors.toList());
    }

    /**
     * 获取所有轮播图列表（管理后台）
     */
    public List<HomeCarouselDTO> getAllCarousels() {
        log.info("获取所有轮播图列表");
        return carouselRepository.findAllList().stream()
            .map(this::toDTO)
            .collect(Collectors.toList());
    }

    /**
     * 根据ID获取轮播图详情
     */
    public HomeCarouselDTO getCarouselById(Long id) {
        log.info("获取轮播图详情: id={}", id);
        HomeCarousel carousel = carouselRepository.findById(id).orElse(null);
        return carousel != null ? toDTO(carousel) : null;
    }

    /**
     * 创建轮播图
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createCarousel(HomeCarouselDTO dto, String operator) {
        log.info("创建轮播图: title={}, operator={}", dto.getTitle(), operator);
        HomeCarousel carousel = toDomain(dto);
        carousel.setCreateBy(operator);
        carousel.setCreateTime(LocalDateTime.now());
        carousel.setDelFlag(0);
        // 20261013-A0-2 端口返回"insert 后含回填 id"的领域模型，id 在这里取
        return carouselRepository.insert(carousel).getId();
    }

    /**
     * 更新轮播图
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateCarousel(Long id, HomeCarouselDTO dto, String operator) {
        log.info("更新轮播图: id={}, operator={}", id, operator);
        HomeCarousel carousel = carouselRepository.findById(id).orElse(null);
        if (carousel == null) {
            throw new IllegalArgumentException("轮播图不存在: " + id);
        }
        carousel.setTitle(dto.getTitle());
        carousel.setImageUrl(dto.getImageUrl());
        carousel.setLinkUrl(dto.getLinkUrl());
        carousel.setTarget(dto.getTarget() != null ? dto.getTarget() : "_self");
        carousel.setSortOrder(dto.getSortOrder() != null ? dto.getSortOrder() : 0);
        carousel.setStatus(dto.getStatus() != null ? dto.getStatus() : 1);
        carousel.setRemark(dto.getRemark());
        carousel.setUpdateBy(operator);
        carousel.setUpdateTime(LocalDateTime.now());
        carouselRepository.updateById(carousel);
    }

    /**
     * 删除轮播图（逻辑删除）
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteCarousel(Long id, String operator) {
        log.info("删除轮播图: id={}, operator={}", id, operator);
        HomeCarousel carousel = carouselRepository.findById(id).orElse(null);
        if (carousel == null) {
            throw new IllegalArgumentException("轮播图不存在: " + id);
        }
        carousel.setDelFlag(1);
        carousel.setUpdateBy(operator);
        carousel.setUpdateTime(LocalDateTime.now());
        carouselRepository.updateById(carousel);
    }

    /**
     * 切换轮播图显示状态
     */
    @Transactional(rollbackFor = Exception.class)
    public void toggleStatus(Long id, String operator) {
        log.info("切换轮播图状态: id={}, operator={}", id, operator);
        HomeCarousel carousel = carouselRepository.findById(id).orElse(null);
        if (carousel == null) {
            throw new IllegalArgumentException("轮播图不存在: " + id);
        }
        carousel.setStatus(carousel.getStatus() == 1 ? 0 : 1);
        carousel.setUpdateBy(operator);
        carousel.setUpdateTime(LocalDateTime.now());
        carouselRepository.updateById(carousel);
    }

    /**
     * 领域模型 -> DTO 转换
     */
    private HomeCarouselDTO toDTO(HomeCarousel carousel) {
        return HomeCarouselDTO.builder()
            .id(carousel.getId())
            .title(carousel.getTitle())
            .imageUrl(carousel.getImageUrl())
            .linkUrl(carousel.getLinkUrl())
            .target(carousel.getTarget())
            .sortOrder(carousel.getSortOrder())
            .status(carousel.getStatus())
            .remark(carousel.getRemark())
            .createBy(carousel.getCreateBy())
            .createTime(carousel.getCreateTime())
            .updateBy(carousel.getUpdateBy())
            .updateTime(carousel.getUpdateTime())
            .build();
    }

    /**
     * DTO -> 领域模型转换（用于新增）
     */
    private HomeCarousel toDomain(HomeCarouselDTO dto) {
        HomeCarousel carousel = new HomeCarousel();
        carousel.setId(dto.getId());
        carousel.setTitle(dto.getTitle());
        carousel.setImageUrl(dto.getImageUrl());
        carousel.setLinkUrl(dto.getLinkUrl());
        carousel.setTarget(dto.getTarget() != null ? dto.getTarget() : "_self");
        carousel.setSortOrder(dto.getSortOrder() != null ? dto.getSortOrder() : 0);
        carousel.setStatus(dto.getStatus() != null ? dto.getStatus() : 1);
        carousel.setRemark(dto.getRemark());
        return carousel;
    }
}
