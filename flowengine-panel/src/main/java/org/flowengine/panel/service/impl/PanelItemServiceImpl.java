package org.flowengine.panel.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import org.flowengine.panel.domain.entity.PanelItem;
import org.flowengine.panel.domain.vo.PanelItemVo;
import org.flowengine.panel.mapper.PanelItemMapper;
import org.flowengine.panel.service.IPanelItemService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 面板项Service实现
 *
 * @author 陈伟华
 */
@Service
public class PanelItemServiceImpl implements IPanelItemService {

    private final PanelItemMapper baseMapper;

    public PanelItemServiceImpl(PanelItemMapper baseMapper) {
        this.baseMapper = baseMapper;
    }

    @Override
    public List<PanelItemVo> selectPanelItemListByConfigId(String configId) {
        return baseMapper.selectPanelItemListByConfigId(configId);
    }

    @Override
    public PanelItemVo selectPanelItemById(String id) {
        return baseMapper.selectPanelItemById(id);
    }

    @Override
    public int insertPanelItem(PanelItem panelItem) {
        if (panelItem.getId() == null) {
            panelItem.setId(IdUtil.fastSimpleUUID());
        }
        return baseMapper.insert(panelItem);
    }

    @Override
    public int updatePanelItem(PanelItem panelItem) {
        return baseMapper.updateById(panelItem);
    }

    @Override
    public int deletePanelItemById(String id) {
        return baseMapper.deleteById(id);
    }

    @Override
    public int deletePanelItemByIds(List<String> ids) {
        return baseMapper.deleteBatchIds(ids);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int updateSortOrder(List<PanelItem> items) {
        if (CollUtil.isEmpty(items)) {
            return 0;
        }
        int count = 0;
        for (PanelItem item : items) {
            count += baseMapper.updateById(item);
        }
        return count;
    }

    @Override
    public int updatePosition(String id, Integer positionX, Integer positionY) {
        PanelItem item = new PanelItem();
        item.setId(id);
        item.setPositionX(positionX);
        item.setPositionY(positionY);
        return baseMapper.updateById(item);
    }

    @Override
    public int toggleVisible(String id) {
        PanelItem item = baseMapper.selectById(id);
        if (item == null) {
            return 0;
        }
        item.setVisible(item.getVisible() == 1 ? 0 : 1);
        return baseMapper.updateById(item);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int batchInsertPanelItem(List<PanelItem> items) {
        if (CollUtil.isEmpty(items)) {
            return 0;
        }
        int count = 0;
        for (PanelItem item : items) {
            if (item.getId() == null) {
                item.setId(IdUtil.fastSimpleUUID());
            }
            count += baseMapper.insert(item);
        }
        return count;
    }
}
