package org.flowengine.infrastructure.report.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.infrastructure.report.persistence.po.ReportExportRecordPO;

/**
 * 报表导出记录 Mapper 接口
 *
 * @author 陈伟华 Team
 * @since 2026-04-17
 */
@Mapper
public interface ReportExportRecordMapper extends BaseMapper<ReportExportRecordPO> {
}