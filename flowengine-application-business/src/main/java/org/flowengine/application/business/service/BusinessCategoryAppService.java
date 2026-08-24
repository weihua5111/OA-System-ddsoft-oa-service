package org.flowengine.application.business.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.business.domain.po.FeBusinessConfigCategoryPO;
import org.flowengine.application.business.domain.vo.BusinessConfigCategoryCreateDTO;
import org.flowengine.application.business.domain.vo.BusinessConfigCategoryUpdateDTO;
import org.flowengine.application.business.domain.vo.BusinessConfigCategoryVO;
import org.flowengine.business.domain.repository.BusinessConfigRepository;
import org.flowengine.common.exception.BusinessException;
import org.flowengine.common.security.SecurityContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 配置分类服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BusinessCategoryAppService {

    private final BusinessConfigRepository configRepository;
    private final BusinessConfigConverter converter;

    /**
     * 查询配置分类列表
     */
    public List<BusinessConfigCategoryVO> listCategories(Long parentId) {
        log.info("查询配置分类列表: parentId={}", parentId);

        Page<FeBusinessConfigCategoryPO> page = new Page<>(1, 100);
        IPage<FeBusinessConfigCategoryPO> pageResult = configRepository.selectCategoryPage(page, parentId);

        return pageResult.getRecords().stream()
                .map(this::convertCategoryToVO)
                .collect(Collectors.toList());
    }

    /**
     * 获取配置分类详情
     */
    public BusinessConfigCategoryVO getCategoryDetail(Long id) {
        log.info("获取配置分类详情: id={}", id);

        FeBusinessConfigCategoryPO po = configRepository.selectCategoryById(id);
        if (po == null) {
            throw new BusinessException("配置分类不存在");
        }

        return convertCategoryToVO(po);
    }

    /**
     * 创建配置分类
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createCategory(BusinessConfigCategoryCreateDTO dto) {
        log.info("创建配置分类: categoryCode={}, categoryName={}", dto.getCategoryCode(), dto.getCategoryName());

        FeBusinessConfigCategoryPO existPo = configRepository.selectCategoryByCode(dto.getCategoryCode());
        if (existPo != null) {
            throw new BusinessException("分类编码已存在");
        }

        FeBusinessConfigCategoryPO po = converter.toCategoryPO(dto);
        po.setEnabled(dto.getStatus() == null || dto.getStatus() == 1);
        po.setCreateBy(SecurityContext.getCurrentUserName());
        po.setCreateTime(java.time.LocalDateTime.now());

        configRepository.insertCategory(po);

        log.info("创建配置分类成功: id={}", po.getId());
        return po.getId();
    }

    /**
     * 更新配置分类
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateCategory(BusinessConfigCategoryUpdateDTO dto) {
        log.info("更新配置分类: id={}", dto.getId());

        FeBusinessConfigCategoryPO po = configRepository.selectCategoryById(dto.getId());
        if (po == null) {
            throw new BusinessException("配置分类不存在");
        }

        converter.toCategoryPO(dto, po);
        if (dto.getStatus() != null) {
            po.setEnabled(dto.getStatus() == 1);
        }
        po.setUpdateBy(SecurityContext.getCurrentUserName());
        po.setUpdateTime(java.time.LocalDateTime.now());

        configRepository.updateCategoryById(po);

        log.info("更新配置分类成功: id={}", dto.getId());
    }

    /**
     * 删除配置分类
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteCategory(Long id) {
        log.info("删除配置分类: id={}", id);

        FeBusinessConfigCategoryPO po = configRepository.selectCategoryById(id);
        if (po == null) {
            throw new BusinessException("配置分类不存在");
        }

        Integer childCount = configRepository.selectChildCountByParentId(id);
        if (childCount != null && childCount > 0) {
            throw new BusinessException("该分类下存在子分类，请先删除子分类");
        }

        Integer configCount = configRepository.selectConfigCountByCategoryId(id);
        if (configCount != null && configCount > 0) {
            throw new BusinessException("该分类下存在配置项，请先删除或移动配置项");
        }

        configRepository.deleteCategoryById(id);

        log.info("删除配置分类成功: id={}", id);
    }

    /**
     * 转换分类实体为VO
     */
    private BusinessConfigCategoryVO convertCategoryToVO(FeBusinessConfigCategoryPO po) {
        BusinessConfigCategoryVO vo = converter.toCategoryVO(po);
        vo.setStatus(po.getEnabled() != null && po.getEnabled() ? 1 : 0);

        Integer configCount = configRepository.selectConfigCountByCategoryId(po.getId());
        vo.setConfigCount(configCount != null ? configCount : 0);

        return vo;
    }
}
