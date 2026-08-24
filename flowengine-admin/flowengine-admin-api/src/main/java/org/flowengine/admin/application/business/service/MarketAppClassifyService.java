package org.flowengine.admin.application.business.service;

import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.domain.model.business.entity.MarketAppClassify;
import org.flowengine.admin.infrastructure.business.mapper.BusinessMarketAppClassifyMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 市场应用分类 服务实现
 *
 * @author ChenWeihua
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MarketAppClassifyService extends ServiceImpl<BusinessMarketAppClassifyMapper, MarketAppClassify> {

    private final BusinessMarketAppClassifyMapper marketAppClassifyMapper;

    /**
     * 查询显示的分类列表
     */
    public List<MarketAppClassify> listShow() {
        return marketAppClassifyMapper.selectShowList();
    }

    /**
     * 按父级查询分类
     */
    public List<MarketAppClassify> listByParentId(Long parentId) {
        return marketAppClassifyMapper.selectByParentId(parentId);
    }

    /**
     * 查询分类树
     */
    public List<MarketAppClassify> getTree() {
        return marketAppClassifyMapper.selectTreeList();
    }

    /**
     * 保存或更新分类
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean saveClassify(MarketAppClassify classify) {
        if (classify.getId() != null) {
            return updateById(classify);
        }
        return save(classify);
    }

    /**
     * 删除分类
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteClassify(Long id) {
        return removeById(id);
    }
}
