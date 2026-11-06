package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.admin.domain.model.business.entity.SysContractRiskCase;

/**
 * 合同风险案例Mapper
 *
 * <p>20261106-chenweihua 全局案例库（不挂合同），当前仅 scan 辅助识别时读取，无独立端点；
 * 建表先行、端点随对应 WP 跟进，避免后续补表时再改迁移号。</p>
 */
@Mapper
public interface SysContractRiskCaseMapper extends BaseMapper<SysContractRiskCase> {
}