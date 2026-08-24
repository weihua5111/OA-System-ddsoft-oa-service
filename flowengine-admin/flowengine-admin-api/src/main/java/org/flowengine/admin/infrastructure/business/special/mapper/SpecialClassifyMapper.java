package org.flowengine.admin.infrastructure.business.special.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.model.business.special.entity.SpecialClassifyPO;

import java.util.List;

/**
 * 专题分类 Mapper
 *
 * @author 陈伟华
 */
@Mapper
public interface SpecialClassifyMapper extends BaseMapper<SpecialClassifyPO> {

    /**
     * 查询所有启用的分类
     */
    default List<SpecialClassifyPO> selectAllEnabled() {
        return selectList(null);
    }

    /**
     * 根据专题类型查询分类
     */
    default List<SpecialClassifyPO> selectBySpecialType(@Param("specialType") String specialType) {
        return selectList(null);
    }

    /**
     * 根据分类编码查询
     */
    default SpecialClassifyPO selectByCode(@Param("code") String code) {
        return selectOne(null);
    }
}
