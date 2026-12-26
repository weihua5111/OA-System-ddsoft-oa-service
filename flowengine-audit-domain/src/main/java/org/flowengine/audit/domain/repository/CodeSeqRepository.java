package org.flowengine.audit.domain.repository;

/**
 * 业务编码序列端口（并发安全自增，租户隔离由基础设施层拦截器保证）。
 */
public interface CodeSeqRepository {

    /** 返回值 ≥ 1，调用方按 PREFIX-YYYY-0001 规则拼接编码 */
    int nextVal(String prefix, String period);
}