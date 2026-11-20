package org.flowengine.oaproject.task.domain.ct.repository;

/**
 * 20261116-chenweihua：定时任务分布式锁网关（ct 重构 T0-07）
 * 事务级 PG 咨询锁：同事务内互斥，提交/回滚自动释放，多实例不重复执行。
 */
public interface JobLockGateway {

    /** 尝试获取事务级咨询锁；false=其他实例正在执行，本次应跳过 */
    boolean tryLock(String lockKey);
}