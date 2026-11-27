package org.flowengine.wiki.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.wiki.infrastructure.persistence.WikiCategoryPO;

/**
 * 20261127-chenweihua
 * 目录 Mapper：CRUD 全部走 BaseMapper + LambdaQueryWrapper，无 XML。
 */
@Mapper
public interface WikiCategoryMapper extends BaseMapper<WikiCategoryPO> {
}
