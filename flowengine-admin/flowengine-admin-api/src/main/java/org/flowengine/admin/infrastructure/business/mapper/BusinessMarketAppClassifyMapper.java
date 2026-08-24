package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.admin.domain.model.business.entity.MarketAppClassify;

import java.util.List;

/**
 * 应用市场分类 Mapper 接口
 *
 * @author ChenWeihua
 */
@Mapper
public interface BusinessMarketAppClassifyMapper extends BaseMapper<MarketAppClassify> {

    /**
     * 查询显示的分类
     */
    List<MarketAppClassify> selectShowList();

    /**
     * 按父级查询
     */
    List<MarketAppClassify> selectByParentId(Long parentId);

    /**
     * 查询所有分类（树形）
     */
    List<MarketAppClassify> selectTreeList();
}
