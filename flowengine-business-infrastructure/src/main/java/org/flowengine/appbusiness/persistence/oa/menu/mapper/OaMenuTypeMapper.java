package org.flowengine.appbusiness.persistence.oa.menu.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.appbusiness.persistence.oa.menu.po.OaMenuTypePO;

/**
 * OA菜单类型Mapper接口
 * 已从 flowengine-application 迁移至 flowengine-business-infrastructure
 *
 * @author ChenWeihua
 */
@Mapper
public interface OaMenuTypeMapper extends BaseMapper<OaMenuTypePO> {

    /**
     * 根据编码查询
     */
    OaMenuTypePO selectByTypeCode(@Param("typeCode") String typeCode);

    /**
     * 查询默认菜单类型
     */
    OaMenuTypePO selectDefault();

    /**
     * 清除所有默认标记
     */
    int clearAllDefault();

    /**
     * 设置为默认
     */
    int setAsDefault(@Param("id") Long id);
}
