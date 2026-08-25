package org.flowengine.oaproject.task.application.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.oaproject.task.application.dto.OaTaskMonitorQueryDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskVO;

/**
 * 上级监控服务（B-P2-02）：按部门/成员 scope 查询并支持下钻。
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaTaskMonitorService {

    /**
     * 按范围分页查询任务（上级透视下钻的数据源）。
     *
     * @param query 范围条件（deptId 部门 / memberId 成员 / riskOnly 仅看风险 / 关键字 / 状态）
     */
    IPage<OaTaskVO> monitorPage(OaTaskMonitorQueryDTO query);
}