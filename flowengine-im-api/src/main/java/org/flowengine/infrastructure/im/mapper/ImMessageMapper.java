package org.flowengine.infrastructure.im.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.im.domain.ImMessagePO;

/**
 * IM Message Mapper
 *
 */
@Mapper
public interface ImMessageMapper extends BaseMapper<ImMessagePO> {
}