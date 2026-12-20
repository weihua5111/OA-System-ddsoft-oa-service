package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 编码号段。20261219-chenweihua：current 只能由数据库原子自增推进，
 * 先查后写会在并发下产生重号。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class CodeSeq extends AssetBaseEntity {

    private String scopeKey;
    private Long ruleId;
    private Long categoryId;
    private String ym;
    private Long current = 0L;
    private Long maxValue;
}
