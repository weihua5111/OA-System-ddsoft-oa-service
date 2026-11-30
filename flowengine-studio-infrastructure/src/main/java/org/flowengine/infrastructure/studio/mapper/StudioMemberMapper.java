package org.flowengine.infrastructure.studio.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.studio.domain.model.entity.StudioMember;

/**  */
@Mapper
public interface StudioMemberMapper extends BaseMapper<StudioMember> {
}
