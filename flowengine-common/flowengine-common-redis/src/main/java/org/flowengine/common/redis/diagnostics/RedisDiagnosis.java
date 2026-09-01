package org.flowengine.common.redis.diagnostics;

import java.util.List;

/**
 * Redis 连接失败诊断结果
 *
 * @param kind     失败分类
 * @param headline 一句话白话结论
 * @param detail   为什么这么判断
 * @param evidence 判断依据（Redis 服务端原话或底层异常信息）
 * @param fixes    修复建议
 *
 * @author 陈伟华
 */
public record RedisDiagnosis(
        RedisFailureKind kind,
        String headline,
        String detail,
        String evidence,
        List<String> fixes
) {
}
