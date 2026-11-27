package org.flowengine.wiki.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.wiki.infrastructure.persistence.WikiVersionPO;

/**
 * 20261127-chenweihua
 * 版本 Mapper：只 insert/查询，(article_id, version_no) 唯一索引兜住并发重复版本号。
 */
@Mapper
public interface WikiVersionMapper extends BaseMapper<WikiVersionPO> {
}
