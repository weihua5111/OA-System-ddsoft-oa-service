package org.flowengine.infrastructure.studio.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.infrastructure.studio.persistence.StudioAiDraftPO;

/** Studio AI 生成草稿 Mapper。 */
@Mapper
public interface StudioAiDraftMapper extends BaseMapper<StudioAiDraftPO> {
}