package org.flowengine.infrastructure.studio.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.infrastructure.studio.persistence.StudioAiSessionPO;

/**
 * Studio AI 多轮编辑会话 Mapper（MyBatis-Plus BaseMapper，无手写 XML，沿用 StudioAiGenerationMapper 约定）。
 * 20261227-chenweihua STUDIO-AI-10
 */
@Mapper
public interface StudioAiSessionMapper extends BaseMapper<StudioAiSessionPO> {
}
