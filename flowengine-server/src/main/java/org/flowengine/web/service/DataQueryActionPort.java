package org.flowengine.web.service;

import java.util.List;
import java.util.Map;

/**
 * 数据查询 AI 原生执行层领域端口：配置查询/公开查询/启停的单一业务语义入口。
 *
 * <p>委派既有确定性应用服务（DataQueryManageService / DataQueryOpenService，真实表 fe_data_query*），
 * 不直写表、不复制限流/过期/次数规则、不吞异常。
 */
public interface DataQueryActionPort {

    /** 数据查询配置分页列表（QUERY）。 */
    Map<String, Object> listConfigs(String keyword, Integer pageNum, Integer pageSize);

    /** 数据查询配置详情（QUERY）。 */
    Map<String, Object> getConfigDetail(String id);

    /** 公开查询执行（QUERY）：按访问码与条件执行，限流/过期/次数规则由领域服务判定。 */
    Map<String, Object> runQuery(String code, List<Map<String, Object>> conditions);

    /** 启用/停用配置（COMMAND，L2）：status 只认 1 启用 / 0 停用。 */
    Map<String, Object> changeStatus(String id, String status, String requestKey);
}
