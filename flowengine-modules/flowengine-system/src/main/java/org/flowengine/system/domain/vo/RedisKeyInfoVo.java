package org.flowengine.system.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * Redis 键信息 VO
 *
 * @author 陈伟华
 */
@Data
public class RedisKeyInfoVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 键名 */
    private String key;

    /** 键类型（string/list/set/zset/hash） */
    private String type;

    /** TTL（秒，-1 表示永不过期） */
    private Long ttl;

    /** TTL 描述 */
    private String ttlText;

    /** 值大小（字节） */
    private Long size;

    /** 值大小（人类可读） */
    private String sizeText;

    /** 元素数量 */
    private Long elements;

    /** 编码方式 */
    private String encoding;

    /** 创建时间 */
    private Long createTime;
}
