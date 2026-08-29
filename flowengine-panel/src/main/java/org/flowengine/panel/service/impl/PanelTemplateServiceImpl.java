package org.flowengine.panel.service.impl;

import cn.hutool.core.bean.BeanUtil;
import org.flowengine.common.json.utils.JsonUtils;
import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.flowengine.common.result.PageResult;
import org.flowengine.panel.domain.bo.PanelConfigBo;
import org.flowengine.panel.domain.entity.PanelConfig;
import org.flowengine.panel.domain.entity.PanelItem;
import org.flowengine.panel.domain.entity.PanelTemplate;
import org.flowengine.panel.domain.vo.PanelTemplateVo;
import org.flowengine.panel.mapper.PanelConfigMapper;
import org.flowengine.panel.mapper.PanelItemMapper;
import org.flowengine.panel.mapper.PanelTemplateMapper;
import org.flowengine.panel.service.IPanelTemplateService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 面板模板Service实现
 *
 * @author 陈伟华
 */
@Service
public class PanelTemplateServiceImpl implements IPanelTemplateService {

    private final PanelTemplateMapper baseMapper;
    private final PanelConfigMapper panelConfigMapper;
    private final PanelItemMapper panelItemMapper;

    public PanelTemplateServiceImpl(PanelTemplateMapper baseMapper,
                                   PanelConfigMapper panelConfigMapper,
                                   PanelItemMapper panelItemMapper) {
        this.baseMapper = baseMapper;
        this.panelConfigMapper = panelConfigMapper;
        this.panelItemMapper = panelItemMapper;
    }

    @Override
    public PageResult<PanelTemplateVo> selectPagePanelTemplateList(PanelConfigBo bo) {
        return baseMapper.selectPagePanelTemplateList(bo);
    }

    @Override
    public PanelTemplateVo selectPanelTemplateById(String id) {
        return baseMapper.selectPanelTemplateById(id);
    }

    @Override
    public int insertPanelTemplate(PanelTemplate template) {
        if (template.getId() == null) {
            template.setId(IdUtil.fastSimpleUUID());
        }
        template.setUseCount(0);
        return baseMapper.insert(template);
    }

    @Override
    public int updatePanelTemplate(PanelTemplate template) {
        return baseMapper.updateById(template);
    }

    @Override
    public int deletePanelTemplateById(String id) {
        return baseMapper.deleteById(id);
    }

    @Override
    public int deletePanelTemplateByIds(List<String> ids) {
        return baseMapper.deleteBatchIds(ids);
    }

    @Override
    public int publishTemplate(String id) {
        PanelTemplate template = new PanelTemplate();
        template.setId(id);
        template.setStatus(2);
        return baseMapper.updateById(template);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String applyTemplate(String templateId, Long userId) {
        PanelTemplate template = baseMapper.selectById(templateId);
        if (template == null) {
            throw new RuntimeException("模板不存在");
        }
        if (template.getStatus() != 2) {
            throw new RuntimeException("模板未发布");
        }
        // 创建面板配置
        PanelConfig newConfig = new PanelConfig();
        newConfig.setId(IdUtil.fastSimpleUUID());
        newConfig.setConfigName(template.getTemplateName());
        newConfig.setConfigCode(template.getTemplateCode() + "_" + System.currentTimeMillis());
        newConfig.setConfigType(1); // 默认工作台类型
        newConfig.setLayoutType("grid");
        newConfig.setConfigJson(template.getConfigJson());
        newConfig.setColumns(12);
        newConfig.setDefaultFlag(0);
        newConfig.setUserId(userId);
        newConfig.setStatus(1);
        newConfig.setSort(0);
        panelConfigMapper.insert(newConfig);

        // 创建面板项
        if (template.getItemsJson() != null && !template.getItemsJson().isEmpty()) {
            List<PanelItem> items = JsonUtils.parseArray(template.getItemsJson(), PanelItem.class);
            for (PanelItem item : items) {
                item.setId(IdUtil.fastSimpleUUID());
                item.setConfigId(newConfig.getId());
                item.setCreateBy(null);
                item.setCreateTime(null);
                item.setUpdateBy(null);
                item.setUpdateTime(null);
                panelItemMapper.insert(item);
            }
        }
        // 更新使用次数
        PanelTemplate updateTemplate = new PanelTemplate();
        updateTemplate.setId(templateId);
        updateTemplate.setUseCount(template.getUseCount() + 1);
        baseMapper.updateById(updateTemplate);

        return newConfig.getId();
    }

    @Override
    public List<PanelTemplate> selectByCategory(String category) {
        return baseMapper.selectByCategory(category);
    }

    @Override
    public List<PanelTemplate> selectRecommendTemplates() {
        return baseMapper.selectRecommendTemplates();
    }
}
