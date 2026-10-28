package org.flowengine.crm.infrastructure.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.flowengine.common.mybatis.core.mapper.BaseMapperPlus;
import org.flowengine.crm.infrastructure.persistence.FeCrmWorkReportPO;

/**
 * CRM 工作报告 Mapper。
 * 20261026-chenweihua：纯 CRUD，无非平凡 SQL，故不写注解 SQL（规范 §1.4：零 XML、零裸 SQL）。
 * 按规范要求 Mapper 必须落在 infrastructure 包下。
 *
 * <p>继承 BaseMapperPlus 而非原生 BaseMapper：批量更新要落到 updateBatchById，
 * 原生 BaseMapper 只提供单条 update，逐条循环在批量编辑场景会放大成 N 次往返。
 */
@Mapper
public interface FeCrmWorkReportMapper extends BaseMapperPlus<FeCrmWorkReportPO, FeCrmWorkReportPO> {
}
