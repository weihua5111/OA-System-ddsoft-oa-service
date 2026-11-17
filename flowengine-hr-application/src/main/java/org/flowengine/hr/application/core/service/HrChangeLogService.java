package org.flowengine.hr.application.core.service;

import org.flowengine.hr.application.core.cmd.HrChangeLogCmd;
import org.flowengine.hr.application.core.query.HrChangeLogQuery;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrChangeLog;

/**
 * 变更留痕应用服务接口（hr_change_log 只增不改不删）。
 * 20261117-chenweihua：append 供各写服务与台账页调用；operator/IP/时间服务端取值防伪造；
 * page 按 entityId+时间倒序追溯单条实体全部变更。
 */
public interface HrChangeLogService {

    /** 追加一条变更留痕，返回主键 */
    Long append(HrChangeLogCmd cmd);

    /** 分页列表（按变更时间倒序，pageSize 上限 500） */
    PageResult<HrChangeLog> page(int pageNum, int pageSize, HrChangeLogQuery query);
}