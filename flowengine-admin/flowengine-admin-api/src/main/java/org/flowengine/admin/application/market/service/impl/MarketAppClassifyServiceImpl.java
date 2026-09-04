package org.flowengine.admin.application.market.service.impl;

import cn.hutool.core.collection.CollUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.market.dto.*;
import org.flowengine.admin.application.market.service.IMarketAppClassifyService;
import org.flowengine.admin.application.market.vo.MarketAppClassifyTreeVO;
import org.flowengine.admin.domain.model.market.entity.MarketAppClassifyEntity;
import org.flowengine.admin.domain.model.market.repository.MarketAppClassifyRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 应用市场-应用分类管理服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MarketAppClassifyServiceImpl implements IMarketAppClassifyService {

    private final MarketAppClassifyRepository classifyRepository;

    @Override
    public List<MarketAppClassifyTreeVO> getList() {
        List<MarketAppClassifyEntity> list = classifyRepository.findAll();
        return list.stream()
                .map(this::toTreeVO)
                .collect(Collectors.toList());
    }

    @Override
    public List<MarketAppClassifyTreeVO> getShowList() {
        List<MarketAppClassifyEntity> list = classifyRepository.findAllEnabled();
        return list.stream()
                .map(this::toTreeVO)
                .collect(Collectors.toList());
    }

    @Override
    public List<MarketAppClassifyTreeVO> getTree() {
        List<MarketAppClassifyEntity> allList = classifyRepository.findAll();
        List<MarketAppClassifyTreeVO> tree = buildTree(allList, 0L);
        return tree;
    }

    @Override
    public MarketAppClassifyTreeVO getById(Long id) {
        var entity = classifyRepository.findById(id);
        return entity.map(this::toTreeVO).orElse(null);
    }

    @Override
    @Transactional
    public Long create(MarketAppClassifyCreateDTO dto) {
        if (classifyRepository.existsByCode(dto.getCode(), null)) {
            throw new IllegalArgumentException("分类编码已存在");
        }

        MarketAppClassifyEntity entity = new MarketAppClassifyEntity();
        entity.setParentId(dto.getParentId() != null ? dto.getParentId() : 0L);
        entity.setName(dto.getName());
        entity.setCode(dto.getCode());
        entity.setIcon(dto.getIcon());
        entity.setSort(dto.getSort() != null ? dto.getSort() : 0);
        entity.setStatus(dto.getStatus() != null ? dto.getStatus() : MarketAppClassifyEntity.STATUS_ENABLED);
        entity.setRemark(dto.getRemark());

        return classifyRepository.save(entity);
    }

    @Override
    @Transactional
    public boolean update(MarketAppClassifyUpdateDTO dto) {
        var entity = classifyRepository.findById(dto.getId());
        if (entity.isEmpty()) {
            return false;
        }

        if (classifyRepository.existsByCode(dto.getCode(), dto.getId())) {
            throw new IllegalArgumentException("分类编码已存在");
        }

        if (dto.getParentId() != null) {
            entity.get().setParentId(dto.getParentId());
        }
        entity.get().setName(dto.getName());
        entity.get().setCode(dto.getCode());
        entity.get().setIcon(dto.getIcon());
        if (dto.getSort() != null) {
            entity.get().setSort(dto.getSort());
        }
        if (dto.getStatus() != null) {
            entity.get().setStatus(dto.getStatus());
        }
        if (dto.getRemark() != null) {
            entity.get().setRemark(dto.getRemark());
        }

        return classifyRepository.update(entity.get());
    }

    @Override
    @Transactional
    public boolean delete(Long id) {
        if (classifyRepository.hasChildren(id)) {
            throw new IllegalStateException("存在子分类，无法删除");
        }
        return classifyRepository.deleteById(id);
    }

    private List<MarketAppClassifyTreeVO> buildTree(List<MarketAppClassifyEntity> allList, Long parentId) {
        return allList.stream()
                .filter(entity -> entity.getParentId().equals(parentId))
                .sorted((a, b) -> {
                    if (a.getSort() == null && b.getSort() == null) return 0;
                    if (a.getSort() == null) return 1;
                    if (b.getSort() == null) return -1;
                    return a.getSort().compareTo(b.getSort());
                })
                .map(entity -> {
                    MarketAppClassifyTreeVO vo = toTreeVO(entity);
                    List<MarketAppClassifyTreeVO> children = buildTree(allList, entity.getId());
                    if (CollUtil.isNotEmpty(children)) {
                        vo.setChildren(children);
                    }
                    return vo;
                })
                .collect(Collectors.toList());
    }

    private MarketAppClassifyTreeVO toTreeVO(MarketAppClassifyEntity entity) {
        MarketAppClassifyTreeVO vo = new MarketAppClassifyTreeVO();
        vo.setId(entity.getId());
        vo.setParentId(entity.getParentId());
        vo.setName(entity.getName());
        vo.setCode(entity.getCode());
        vo.setIcon(entity.getIcon());
        vo.setSort(entity.getSort());
        vo.setStatus(entity.getStatus());
        vo.setRemark(entity.getRemark());
        return vo;
    }
}
