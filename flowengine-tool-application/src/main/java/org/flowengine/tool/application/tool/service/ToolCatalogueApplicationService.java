package org.flowengine.tool.application.tool.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.flowengine.tool.domain.model.tool.entity.ToolCatalogue;
import org.flowengine.tool.infrastructure.tool.mapper.ToolCatalogueMapper;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 20260329-陈伟华-目录应用服务
 * 迁移自 jeespring-framework/catalogue/
 */
@Service
@RequiredArgsConstructor
public class ToolCatalogueApplicationService {

    private final ToolCatalogueMapper catalogueMapper;

    public List<ToolCatalogue> list(String parentId, String type) {
        LambdaQueryWrapper<ToolCatalogue> w = Wrappers.lambdaQuery();
        if (parentId != null && !parentId.isBlank()) {
            w.eq(ToolCatalogue::getParentId, parentId);
        } else {
            w.isNull(ToolCatalogue::getParentId);
        }
        if (type != null && !type.isBlank()) {
            w.eq(ToolCatalogue::getType, type);
        }
        w.orderByAsc(ToolCatalogue::getSort);
        return catalogueMapper.selectList(w);
    }

    public List<ToolCatalogue> tree(String type) {
        LambdaQueryWrapper<ToolCatalogue> w = Wrappers.lambdaQuery();
        if (type != null && !type.isBlank()) {
            w.eq(ToolCatalogue::getType, type);
        }
        w.orderByAsc(ToolCatalogue::getSort);
        return catalogueMapper.selectList(w);
    }

    public ToolCatalogue getById(String id) {
        return catalogueMapper.selectById(id);
    }

    @Transactional(rollbackFor = Exception.class)
    public ToolCatalogue save(ToolCatalogue catalogue, String userId) {
        LocalDateTime now = LocalDateTime.now();
        if (catalogue.getId() == null || catalogue.getId().isBlank()) {
            catalogue.setCreateBy(userId);
            catalogue.setCreateTime(now);
            catalogue.setUpdateBy(userId);
            catalogue.setUpdateTime(now);
            if (catalogue.getDelFlag() == null) {
                catalogue.setDelFlag("0");
            }
            catalogueMapper.insert(catalogue);
        } else {
            catalogue.setUpdateBy(userId);
            catalogue.setUpdateTime(now);
            catalogueMapper.updateById(catalogue);
        }
        return catalogue;
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean delete(String id) {
        int count = catalogueMapper.selectCount(
                Wrappers.<ToolCatalogue>lambdaQuery().eq(ToolCatalogue::getParentId, id)
        ).intValue();
        if (count > 0) {
            throw new ServiceException("存在子目录，无法删除");
        }
        return catalogueMapper.deleteById(id) > 0;
    }
}
