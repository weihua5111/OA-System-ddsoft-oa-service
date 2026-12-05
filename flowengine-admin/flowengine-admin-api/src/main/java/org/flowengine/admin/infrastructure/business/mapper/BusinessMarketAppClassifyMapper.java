package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.model.business.entity.MarketAppClassify;

import java.util.List;

/**
 * 应用市场分类 Mapper 接口
 *
 * <p>三个自定义方法的 SQL 定义见
 * {@code resources/mapper/business/BusinessMarketAppClassifyMapper.xml}
 * —— MyBatis-Plus 只对标准 CRUD 方法注入 SQL，自定义方法名不会自动生成语句。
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
    List<MarketAppClassify> selectByParentId(@Param("parentId") Long parentId);

    /**
     * 查询所有分类（树形）
     */
    List<MarketAppClassify> selectTreeList();
}
