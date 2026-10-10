package org.flowengine.okr.infrastructure.integration.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.okr.infrastructure.integration.po.CollabTaskPO;

/**
 * 任务表只读 Mapper（外域表）。
 *
 * <p>20261010-chenweihua：只用于 OkrTaskGatewayImpl 的批量读与一键拆解时的批量写。
 * <b>OKR 的任何领域服务、应用服务都不得注入本 Mapper</b>——它们是经 OkrTaskGateway 端口访问的。
 *
 * <p>命名带 Read 后缀是刻意的提示：本 Mapper 属于跨域只读通道，
 * 让它看起来「像 OKR 自己的持久化」会诱使后来者直接注入使用。
 */
@Mapper
public interface CollabTaskReadMapper extends BaseMapper<CollabTaskPO> {
}
