package org.flowengine.im.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.im.infrastructure.persistence.po.ImSysMessagePO;

@Mapper
public interface ImSysMessageMapper extends BaseMapper<ImSysMessagePO> {}
