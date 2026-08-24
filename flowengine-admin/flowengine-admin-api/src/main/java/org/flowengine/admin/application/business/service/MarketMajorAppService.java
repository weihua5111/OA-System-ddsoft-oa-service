package org.flowengine.admin.application.business.service;

import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.domain.model.business.entity.MarketMajorApp;
import org.flowengine.admin.infrastructure.business.mapper.MarketMajorAppMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 市场专业应用 服务实现
 *
 * @author ChenWeihua
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MarketMajorAppService extends ServiceImpl<MarketMajorAppMapper, MarketMajorApp> {

    private final MarketMajorAppMapper marketMajorAppMapper;

    /**
     * 根据分类ID查询
     */
    public List<MarketMajorApp> listByClassifyId(Long classifyId) {
        return marketMajorAppMapper.selectByClassifyId(classifyId);
    }

    /**
     * 查询已启用的应用
     */
    public List<MarketMajorApp> listEnabled() {
        return marketMajorAppMapper.selectEnabled();
    }

    /**
     * 按类型查询
     */
    public List<MarketMajorApp> listByType(String type) {
        return marketMajorAppMapper.selectByType(type);
    }

    /**
     * 保存或更新应用
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean saveApp(MarketMajorApp app) {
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
