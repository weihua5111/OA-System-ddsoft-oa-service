package org.flowengine.workflow.application.portal.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.portal.dto.HomeCarouselDTO;
import org.flowengine.workflow.infrastructure.portal.mapper.HomeCarouselMapper;
import org.flowengine.workflow.infrastructure.portal.persistence.HomeCarouselPO;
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

    private final HomeCarouselMapper carouselMapper;

    /**
     * 获取已启用的轮播图列表（公开接口）
     */
    public List<HomeCarouselDTO> getActiveCarousels() {
        log.info("获取已启用的轮播图列表");
        return carouselMapper.selectActiveList().stream()
            .map(this::toDTO)
            .collect(Collectors.toList());
    }

    /**
     * 获取所有轮播图列表（管理后台）
     */
    public List<HomeCarouselDTO> getAllCarousels() {
        log.info("获取所有轮播图列表");
        return carouselMapper.selectAllList().stream()
            .map(this::toDTO)
            .collect(Collectors.toList());
    }

    /**
     * 根据ID获取轮播图详情
     */
    public HomeCarouselDTO getCarouselById(Long id) {
        log.info("获取轮播图详情: id={}", id);
        HomeCarouselPO po = carouselMapper.selectById(id);
        return po != null ? toDTO(po) : null;
    }

    /**
     * 创建轮播图
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createCarousel(HomeCarouselDTO dto, String operator) {
        log.info("创建轮播图: title={}, operator={}", dto.getTitle(), operator);
        HomeCarouselPO po = toPO(dto);
        po.setCreateBy(operator);
        po.setCreateTime(LocalDateTime.now());
        po.setDelFlag(0);
        carouselMapper.insert(po);
        return po.getId();
    }

    /**
     * 更新轮播图
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateCarousel(Long id, HomeCarouselDTO dto, String operator) {
        log.info("更新轮播图: id={}, operator={}", id, operator);
        HomeCarouselPO po = carouselMapper.selectById(id);
        if (po == null) {
            throw new IllegalArgumentException("轮播图不存在: " + id);
        }
        po.setTitle(dto.getTitle());
        po.setImageUrl(dto.getImageUrl());
        po.setLinkUrl(dto.getLinkUrl());
        po.setTarget(dto.getTarget() != null ? dto.getTarget() : "_self");
        po.setSortOrder(dto.getSortOrder() != null ? dto.getSortOrder() : 0);
        po.setStatus(dto.getStatus() != null ? dto.getStatus() : 1);
        po.setRemark(dto.getRemark());
        po.setUpdateBy(operator);
        po.setUpdateTime(LocalDateTime.now());
        carouselMapper.updateById(po);
    }

    /**
     * 删除轮播图（逻辑删除）
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteCarousel(Long id, String operator) {
        log.info("删除轮播图: id={}, operator={}", id, operator);
        HomeCarouselPO po = carouselMapper.selectById(id);
        if (po == null) {
            throw new IllegalArgumentException("轮播图不存在: " + id);
        }
        po.setDelFlag(1);
        po.setUpdateBy(operator);
        po.setUpdateTime(LocalDateTime.now());
        carouselMapper.updateById(po);
    }

    /**
     * 切换轮播图显示状态
     */
    @Transactional(rollbackFor = Exception.class)
    public void toggleStatus(Long id, String operator) {
        log.info("切换轮播图状态: id={}, operator={}", id, operator);
        HomeCarouselPO po = carouselMapper.selectById(id);
        if (po == null) {
            throw new IllegalArgumentException("轮播图不存在: " + id);
        }
        po.setStatus(po.getStatus() == 1 ? 0 : 1);
        po.setUpdateBy(operator);
        po.setUpdateTime(LocalDateTime.now());
        carouselMapper.updateById(po);
    }

    /**
     * PO -> DTO 转换
     */
    private HomeCarouselDTO toDTO(HomeCarouselPO po) {
        return HomeCarouselDTO.builder()
            .id(po.getId())
            .title(po.getTitle())
            .imageUrl(po.getImageUrl())
            .linkUrl(po.getLinkUrl())
            .target(po.getTarget())
            .sortOrder(po.getSortOrder())
            .status(po.getStatus())
            .remark(po.getRemark())
            .createBy(po.getCreateBy())
            .createTime(po.getCreateTime())
            .updateBy(po.getUpdateBy())
            .updateTime(po.getUpdateTime())
            .build();
    }

    /**
     * DTO -> PO 转换（用于新增）
     */
    private HomeCarouselPO toPO(HomeCarouselDTO dto) {
        HomeCarouselPO po = new HomeCarouselPO();
        po.setId(dto.getId());
        po.setTitle(dto.getTitle());
        po.setImageUrl(dto.getImageUrl());
        po.setLinkUrl(dto.getLinkUrl());
        po.setTarget(dto.getTarget() != null ? dto.getTarget() : "_self");
        po.setSortOrder(dto.getSortOrder() != null ? dto.getSortOrder() : 0);
        po.setStatus(dto.getStatus() != null ? dto.getStatus() : 1);
        po.setRemark(dto.getRemark());
        return po;
    }
}
