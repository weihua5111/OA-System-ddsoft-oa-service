package org.flowengine.infrastructure.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.pm.domain.model.entity.PmComment;
import org.apache.ibatis.annotations.Mapper;

/** pm_comment Mapper（ */
@Mapper
public interface PmCommentMapper extends BaseMapper<PmComment> {
}
