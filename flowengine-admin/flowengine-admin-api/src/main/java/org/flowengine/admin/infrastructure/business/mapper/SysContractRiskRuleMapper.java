package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.admin.domain.model.business.entity.SysContractRiskRule;

/**
 * 合同风险规则Mapper
 *
 * <p>20261106-chenweihua 全局规则表（不挂合同），scan 时按启用标记全量读取；规则维护端点
 * 不在 B1 范围（方案仅要求 scan 读取），建表先行避免迁移号后补。</p>
 */
@Mapper
public interface SysContractRiskRuleMapper extends BaseMapper<SysContractRiskRule> {
}