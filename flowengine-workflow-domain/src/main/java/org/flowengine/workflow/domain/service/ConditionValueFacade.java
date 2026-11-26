package org.flowengine.workflow.domain.service;

import java.util.Map;

/**
 * 20261126-chenweihua 条件用户比较值取数门面（SQL查询 / 接口获取）。
 * 为什么放领域层接口：执行外部 SQL/HTTP 属基础设施动作，应用层只依赖本接口，
 * 实现收在 infrastructure 单一边界，便于整体替换与超时/安全口径统一。
 */
public interface ConditionValueFacade {

    /**
     * 执行配置的 SELECT 语句取第一行第一列值。
     * conn 为空时用系统主数据源；非空时按 host/port/database/username/password 连指定库。
     * 取数失败返回 null（条件按空值参与比较），不抛异常打断提交。
     */
    String fetchBySql(Map<String, Object> conn, String sql);

    /**
     * GET 请求配置的外部接口，响应体整体作为比较值。
     * 取数失败返回 null，不抛异常打断提交。
     */
    String fetchByInterface(Map<String, Object> conn, String url);
}