package org.flowengine.okr.infrastructure.integration.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.okr.infrastructure.integration.po.OaProjectReadPO;

/**
 * 项目表只读 Mapper（外域表）。
 *
 * <p>20261010-chenweihua：仅供 OkrProjectGatewayImpl 使用。
 * 命名带 Read 后缀：方案 §1.2 P3 明确 OKR 对项目是<b>只读</b>关系，
 * 本 Mapper 不提供任何写路径的正当用途。
 */
@Mapper
public interface OaProjectReadMapper extends BaseMapper<OaProjectReadPO> {
}
