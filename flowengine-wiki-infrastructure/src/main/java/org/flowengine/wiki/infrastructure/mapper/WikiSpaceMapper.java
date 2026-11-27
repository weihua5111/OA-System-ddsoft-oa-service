package org.flowengine.wiki.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.wiki.infrastructure.persistence.WikiSpacePO;

/**
 * 20261127-chenweihua
 * 空间 Mapper：CRUD 全部走 BaseMapper + LambdaQueryWrapper，无 XML。
 */
@Mapper
public interface WikiSpaceMapper extends BaseMapper<WikiSpacePO> {
}
