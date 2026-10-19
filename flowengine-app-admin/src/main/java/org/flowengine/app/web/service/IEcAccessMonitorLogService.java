package org.flowengine.app.web.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.app.web.domain.bo.EcAccessMonitorLogBo;
import org.flowengine.app.web.domain.vo.EcAccessMonitorLogVo;

import java.util.List;

/**
 * 访问监控日志服务接口
 */
public interface IEcAccessMonitorLogService {

    /** 按条件查询当前用户监控日志，visitTime 倒序 */
    List<EcAccessMonitorLogVo> listByCurrentUser(EcAccessMonitorLogBo bo);

    /** 数据库层分页（监控日志无限增长，禁止全表载入内存） */
    Page<EcAccessMonitorLogVo> pageByCurrentUser(EcAccessMonitorLogBo bo, int pageNum, int pageSize);

    /** 上报单条日志 */
    boolean record(EcAccessMonitorLogBo bo);

    /** 批量上报日志 */
    boolean batchRecord(List<EcAccessMonitorLogBo> records);

    /** 清空当前用户全部监控日志 */
    boolean clear();
}
