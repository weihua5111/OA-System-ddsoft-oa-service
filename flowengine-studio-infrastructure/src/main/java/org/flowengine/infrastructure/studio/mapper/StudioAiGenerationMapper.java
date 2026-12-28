package org.flowengine.infrastructure.studio.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.infrastructure.studio.persistence.StudioAiGenerationPO;

/**
 * Studio AI 生成 run 记录 Mapper（MyBatis-Plus BaseMapper，无手写 XML，沿用既有 StudioAiDraftMapper 约定）。
 * 20261227-chenweihua STUDIO-AI-08 WP2
 */
@Mapper
public interface StudioAiGenerationMapper extends BaseMapper<StudioAiGenerationPO> {
}
