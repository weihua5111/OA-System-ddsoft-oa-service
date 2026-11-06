package org.flowengine.community.infrastructure.info.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.community.infrastructure.info.persistence.InfoArticleLogPO;

/**
 * 信息文章操作日志 Mapper
 *
 * @author flowengine
 * @since JDK 25
 */
@Mapper
public interface InfoArticleLogMapper extends BaseMapper<InfoArticleLogPO> {
}
