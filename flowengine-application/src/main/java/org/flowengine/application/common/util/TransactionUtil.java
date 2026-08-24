package org.flowengine.application.common.util;

import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 事务工具类
 * 提供事务相关的辅助方法
 */
public class TransactionUtil {

    /**
     * 判断当前是否在事务中
     */
    public static boolean isInTransaction() {
        return TransactionSynchronizationManager.isActualTransactionActive();
    }

    /**
     * 获取当前事务的名称（如果有）
     */
    public static String getCurrentTransactionName() {
        return TransactionSynchronizationManager.getCurrentTransactionName();
    }

    /**
     * 判断当前事务是否为 readOnly
     */
    public static boolean isReadOnly() {
        return TransactionSynchronizationManager.isCurrentTransactionReadOnly();
    }
}