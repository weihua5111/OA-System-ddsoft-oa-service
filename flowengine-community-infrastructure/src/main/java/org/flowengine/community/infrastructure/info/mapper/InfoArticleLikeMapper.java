package org.flowengine.community.infrastructure.info.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.community.infrastructure.info.persistence.InfoArticleLikePO;

/**
 * 信息文章点赞 Mapper
 *
 * @author flowengine
 * @since JDK 25
 */
@Mapper
public interface InfoArticleLikeMapper extends BaseMapper<InfoArticleLikePO> {
}