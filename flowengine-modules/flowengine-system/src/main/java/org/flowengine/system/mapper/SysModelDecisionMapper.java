package org.flowengine.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.system.domain.SysModelDecision;

/**
 * 模型决策留痕 Mapper。
 * 同目录既有 Mapper（SysModelUsageMapper / SysModelEndpointMapper）均不加 @Mapper，
 * 由 MybatisPlusConfig 的 @MapperScan("org.flowengine.**.mapper") 统一扫描，这里沿用同一约定。
 */
public interface SysModelDecisionMapper extends BaseMapper<SysModelDecision> {
}
