package org.flowengine.admin.application.business.service;

import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.domain.model.business.entity.MarketQuicklyApp;
import org.flowengine.admin.infrastructure.business.mapper.MarketQuicklyAppMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 市场快捷应用 服务实现
 *
 * @author ChenWeihua
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MarketQuicklyAppService extends ServiceImpl<MarketQuicklyAppMapper, MarketQuicklyApp> {

    private final MarketQuicklyAppMapper marketQuicklyAppMapper;

    /**
     * 根据分类ID查询
     */
    public List<MarketQuicklyApp> listByClassifyId(Long classifyId) {
        return marketQuicklyAppMapper.selectByClassifyId(classifyId);
    }

    /**
     * 查询已启用的应用
     */
    public List<MarketQuicklyApp> listEnabled() {
        return marketQuicklyAppMapper.selectEnabled();
    }

    /**
     * 按搜索用查询
     */
    public List<MarketQuicklyApp> listBySearchFor(Integer searchFor) {
        return marketQuicklyAppMapper.selectBySearchFor(searchFor);
    }

    /**
     * 保存或更新应用
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean saveApp(MarketQuicklyApp app) {
        if (app.getId() != null) {
            return updateById(app);
        }
        return save(app);
    }

    /**
     * 删除应用
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteApp(Long id) {
        return removeById(id);
    }
}
