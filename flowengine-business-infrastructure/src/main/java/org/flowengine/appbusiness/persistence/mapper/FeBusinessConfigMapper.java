package org.flowengine.appbusiness.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.business.domain.po.FeBusinessConfigPO;

/**
 * 业务配置Mapper接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface FeBusinessConfigMapper extends BaseMapper<FeBusinessConfigPO> {

    /**
     * 分页查询业务配置列表
     */
    IPage<FeBusinessConfigPO> selectConfigPage(Page<FeBusinessConfigPO> page, @Param("dto") FeBusinessConfigPO dto);

    /**
     * 根据ID查询业务配置详情
     */
    FeBusinessConfigPO selectConfigById(@Param("id") Long id);

    /**
     * 根据配置编码查询
     */
    FeBusinessConfigPO selectConfigByCode(@Param("configCode") String configCode);

    /**
     * 查询配置分类下的配置数量
     */
    Integer selectConfigCountByCategoryId(@Param("categoryId") Long categoryId);
}
