package org.flowengine.community.infrastructure.info.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.community.infrastructure.info.persistence.InfoArticleReplyContentPO;

/**
 * 信息回复内容 Mapper
 *
 * @author flowengine
 * @since JDK 25
 */
@Mapper
public interface InfoArticleReplyContentMapper extends BaseMapper<InfoArticleReplyContentPO> {
}