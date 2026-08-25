package org.flowengine.search.infrastructure.search.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.search.infrastructure.search.persistence.FeSearchIndexConfigPO;

import java.util.List;

/**
 * 搜索索引配置Mapper
 *
 * @author 陈伟华
 */
@Mapper
public interface FeSearchIndexConfigMapper extends BaseMapper<FeSearchIndexConfigPO> {

    /**
     * 查询已启用的索引配置
     */
    List<FeSearchIndexConfigPO> selectEnabled();

    /**
     * 根据模块名查询
     */
    FeSearchIndexConfigPO selectByIndexName(@Param("indexName") String indexName);
}
