package org.flowengine.common.core.utils;

import cn.hutool.core.lang.Snowflake;
import cn.hutool.core.util.IdUtil;
import org.flowengine.common.core.exception.ServiceException;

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

    /**
     * 把字符串形态的主键解析成数字主键
     * <p>
     * 本仓实表主键统一是 bigint（雪花 ID），但接口层 / DTO 仍是 String，
     * 落到 MyBatis 参数上必须转成 Long —— 直接把 String 绑给 bigint 列，
     * PostgreSQL 会报「operator does not exist: bigint = character varying」。
     *
     * @param id 字符串主键
     * @return 数字主键；入参为空返回 null
     */
    public static Long parse(String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(id.trim());
        } catch (NumberFormatException e) {
            throw new ServiceException("主键格式不正确：{}", id);
        }
    }
}
