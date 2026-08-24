package org.flowengine.appbusiness.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.business.domain.po.FeBusinessSpecialPO;

/**
 * 业务专题Mapper接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface FeBusinessSpecialMapper extends BaseMapper<FeBusinessSpecialPO> {

    /**
     * 分页查询专题列表
     */
    IPage<FeBusinessSpecialPO> selectSpecialPage(Page<FeBusinessSpecialPO> page, @Param("dto") FeBusinessSpecialPO dto);

    /**
     * 根据ID查询专题详情
     */
    FeBusinessSpecialPO selectSpecialById(@Param("id") Long id);

    /**
     * 根据专题编码查询
     */
    FeBusinessSpecialPO selectSpecialByCode(@Param("specialCode") String specialCode);

    /**
     * 查询启用的专题列表
     */
    IPage<FeBusinessSpecialPO> selectEnabledSpecialPage(Page<FeBusinessSpecialPO> page);
}
