package org.flowengine.wiki.infrastructure.persistence;

import lombok.Data;

/**
 * 20261127-chenweihua
 * 聚合计数行（GROUP BY 查询的通用载体）。
 * 【为什么不用 Map】PG 会把未加引号的别名折叠成小写，MyBatis 又可能按
 * map-underscore-to-camel-case 转键名，Map 取值大小写不稳定；用类型化行更可靠。
 */
@Data
public class WikiCountRow {

    /** 分组键：空间 id 或目录 id（SQL 中别名为 target_id） */
    private Long targetId;

    /** 计数（SQL 中别名为 cnt） */
    private Long cnt;
}
