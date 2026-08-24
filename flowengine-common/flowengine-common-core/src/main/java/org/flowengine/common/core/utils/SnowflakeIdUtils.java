package org.flowengine.common.core.utils;

import cn.hutool.core.lang.Snowflake;
import cn.hutool.core.util.IdUtil;

/**
 * 雪花算法工具类
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class SnowflakeIdUtils {

    private static final Snowflake SNOWFLAKE = IdUtil.getSnowflake();

    /**
     * 获取下一个ID
     */
    public static long nextId() {
        return SNOWFLAKE.nextId();
    }

    /**
     * 获取下一个ID字符串
     */
    public static String nextIdStr() {
        return String.valueOf(SNOWFLAKE.nextId());
    }

    /**
     * 获取带分片的下一个ID
     *
     * @param workerId 工作节点ID
     */
    public static long nextId(long workerId) {
        Snowflake snowflake = IdUtil.getSnowflake(workerId);
        return snowflake.nextId();
    }

    /**
     * 获取带分片的下一个ID
     *
     * @param workerId 工作节点ID
     * @param dataCenterId 数据中心ID
     */
    public static long nextId(long workerId, long dataCenterId) {
        Snowflake snowflake = IdUtil.getSnowflake(workerId, dataCenterId);
        return snowflake.nextId();
    }
}
