package org.flowengine.app.web.mapper;

import org.flowengine.app.web.domain.entity.EcBookmark;
import org.flowengine.app.web.domain.vo.EcBookmarkVo;
import org.flowengine.common.mybatis.core.mapper.BaseMapperPlus;

/**
 * 书签数据访问层
 * <p>第二个泛型传 VO，使 currentVoClass() 正确；实体转 VO 采用手写转换，不依赖自动映射。</p>
 */
public interface EcBookmarkMapper extends BaseMapperPlus<EcBookmark, EcBookmarkVo> {
}
