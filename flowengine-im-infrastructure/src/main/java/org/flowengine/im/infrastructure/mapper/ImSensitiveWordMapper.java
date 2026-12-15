package org.flowengine.im.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.im.domain.model.entity.ImSensitiveWord;
import org.flowengine.im.infrastructure.persistence.po.ImSensitiveWordPO;

/**
 * IM敏感词Mapper
 *
 */
@Mapper
public interface ImSensitiveWordMapper extends BaseMapper<ImSensitiveWordPO> {
}
