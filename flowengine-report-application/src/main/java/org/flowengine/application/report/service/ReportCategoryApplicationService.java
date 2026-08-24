package org.flowengine.application.report.service;

import org.flowengine.domain.model.report.entity.ReportCategory;
import org.flowengine.domain.repository.report.ReportCategoryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.report.dto.ReportCategoryRequestDTO;
import org.flowengine.application.report.dto.ReportCategoryResponseDTO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 报表分类应用服务
 *
 * @author 陈伟华 Team
 * @since 2026-04-17
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReportCategoryApplicationService {

    private final ReportCategoryRepository reportCategoryRepository;

    /**
     * 创建分类
     */
    @Transactional(rollbackFor = Exception.class)
    public ReportCategoryResponseDTO createCategory(ReportCategoryRequestDTO request, Long createBy) {
        log.info("创建分类: name={}, parentId={}", request.getCategoryName(), request.getParentId());

        ReportCategory category = toEntity(request);
        category.setCreateBy(createBy);
        category.setCreateTime(LocalDateTime.now());
        category.setDelFlag(false);
        category.setReportCount(0);

        // 计算层级和路径
        if (request.getParentId() != null && request.getParentId() > 0) {
            ReportCategory parent = reportCategoryRepository.findById(request.getParentId())
                    .orElseThrow(() -> new IllegalArgumentException("父分类不存在"));
            category.setLevel(parent.getLevel() + 1);
            category.setTreePath(parent.getTreePath() + request.getParentId() + "/");
            category.setIsLeaf(true);
            // 更新父分类为非叶子节点
            parent.setIsLeaf(false);
            reportCategoryRepository.update(parent);
        } else {
            category.setParentId(0L);
            category.setLevel(1);
            category.setTreePath("/");
            category.setIsLeaf(true);
        }

        ReportCategory created = reportCategoryRepository.save(category);
        return toResponseDTO(created);
    }

    /**
     * 更新分类
     */
    @Transactional(rollbackFor = Exception.class)
    public ReportCategoryResponseDTO updateCategory(ReportCategoryRequestDTO request, Long updateBy) {
        log.info("更新分类: id={}, name={}", request.getCategoryId(), request.getCategoryName());

        ReportCategory category = reportCategoryRepository.findById(request.getCategoryId())
                .orElseThrow(() -> new IllegalArgumentException("分类不存在"));

        category.setCategoryName(request.getCategoryName());
        category.setCategoryCode(request.getCategoryCode());
        category.setIcon(request.getIcon());
        category.setDescription(request.getDescription());
        category.setSortOrder(request.getSortOrder());
        category.setStatus(request.getStatus());
        category.setUpdateBy(updateBy);
        category.setUpdateTime(LocalDateTime.now());

        ReportCategory updated = reportCategoryRepository.update(category);
        return toResponseDTO(updated);
    }

    /**
     * 根据ID查询分类
     */
    public ReportCategoryResponseDTO getById(Long categoryId) {
        ReportCategory category = reportCategoryRepository.findById(categoryId)
                .orElseThrow(() -> new IllegalArgumentException("分类不存在"));
        return toResponseDTO(category);
    }

    /**
     * 获取分类树
     */
    public List<ReportCategoryResponseDTO> getCategoryTree() {
        List<ReportCategory> allCategories = reportCategoryRepository.findAll();
        return buildTree(allCategories, 0L);
    }

    /**
     * 获取顶级分类列表
     */
    public List<ReportCategoryResponseDTO> getRootCategories() {
        List<ReportCategory> rootCategories = reportCategoryRepository.findRootCategories();
        return rootCategories.stream().map(this::toResponseDTO).collect(Collectors.toList());
    }

    /**
     * 获取子分类列表
     */
    public List<ReportCategoryResponseDTO> getChildren(Long parentId) {
        List<ReportCategory> children = reportCategoryRepository.findByParentId(parentId);
        return children.stream().map(this::toResponseDTO).collect(Collectors.toList());
    }

    /**
     * 删除分类
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteCategory(Long categoryId) {
        log.info("删除分类: id={}", categoryId);

        ReportCategory category = reportCategoryRepository.findById(categoryId)
                .orElseThrow(() -> new IllegalArgumentException("分类不存在"));

        // 检查是否有子分类
        List<ReportCategory> children = reportCategoryRepository.findByParentId(categoryId);
        if (!children.isEmpty()) {
            throw new IllegalStateException("该分类下存在子分类，无法删除");
        }

        // 检查是否有报表
        if (category.getReportCount() != null && category.getReportCount() > 0) {
            throw new IllegalStateException("该分类下存在报表，无法删除");
        }

        return reportCategoryRepository.deleteById(categoryId);
    }

    /**
     * 检查分类名称是否存在
     */
    public boolean existsByName(String categoryName, Long parentId, Long excludeId) {
        return reportCategoryRepository.existsByName(categoryName, parentId, excludeId);
    }

    /**
     * 移动分类
     */
    @Transactional(rollbackFor = Exception.class)
    public ReportCategoryResponseDTO moveCategory(Long categoryId, Long newParentId) {
        log.info("移动分类: id={}, newParentId={}", categoryId, newParentId);

        ReportCategory category = reportCategoryRepository.findById(categoryId)
                .orElseThrow(() -> new IllegalArgumentException("分类不存在"));

        if (newParentId != null && newParentId > 0) {
            ReportCategory newParent = reportCategoryRepository.findById(newParentId)
                    .orElseThrow(() -> new IllegalArgumentException("目标父分类不存在"));
            category.setParentId(newParentId);
            category.setLevel(newParent.getLevel() + 1);
            category.setTreePath(newParent.getTreePath() + newParentId + "/");
        } else {
            category.setParentId(0L);
            category.setLevel(1);
            category.setTreePath("/");
        }

        ReportCategory updated = reportCategoryRepository.update(category);
        return toResponseDTO(updated);
    }

    /**
     * 构建分类树
     */
    private List<ReportCategoryResponseDTO> buildTree(List<ReportCategory> allCategories, Long parentId) {
        List<ReportCategoryResponseDTO> tree = new ArrayList<>();

        List<ReportCategory> children = allCategories.stream()
                .filter(c -> (c.getParentId() == null && parentId == 0L) ||
                            (c.getParentId() != null && c.getParentId().equals(parentId)))
                .collect(Collectors.toList());

        for (ReportCategory category : children) {
            ReportCategoryResponseDTO dto = toResponseDTO(category);
            List<ReportCategoryResponseDTO> childTree = buildTree(allCategories, category.getCategoryId());
            dto.setChildren(childTree);
            tree.add(dto);
        }

        return tree;
    }

    /**
     * DTO 转实体
     */
    private ReportCategory toEntity(ReportCategoryRequestDTO dto) {
        return ReportCategory.builder()
                .categoryName(dto.getCategoryName())
                .categoryCode(dto.getCategoryCode())
                .parentId(dto.getParentId())
                .icon(dto.getIcon())
                .description(dto.getDescription())
                .sortOrder(dto.getSortOrder())
                .status(dto.getStatus() != null ? dto.getStatus() : "0")
                .build();
    }

    /**
     * 实体转DTO
     */
    private ReportCategoryResponseDTO toResponseDTO(ReportCategory entity) {
        ReportCategoryResponseDTO dto = new ReportCategoryResponseDTO();
        dto.setCategoryId(entity.getCategoryId());
        dto.setCategoryName(entity.getCategoryName());
        dto.setCategoryCode(entity.getCategoryCode());
        dto.setParentId(entity.getParentId());
        dto.setIcon(entity.getIcon());
        dto.setDescription(entity.getDescription());
        dto.setSortOrder(entity.getSortOrder());
        dto.setLevel(entity.getLevel());
        dto.setTreePath(entity.getTreePath());
        dto.setIsLeaf(entity.getIsLeaf());
        dto.setStatus(entity.getStatus());
        dto.setReportCount(entity.getReportCount());
        dto.setCreateTime(entity.getCreateTime());
        dto.setUpdateTime(entity.getUpdateTime());
        return dto;
    }
}