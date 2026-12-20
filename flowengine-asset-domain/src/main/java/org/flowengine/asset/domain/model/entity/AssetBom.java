package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDate;

/** BOM 版本；业务版本号与乐观锁 revision 是两个不同概念；显式字段便于领域策略直接校验，不依赖持久化框架。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetBom extends AssetBaseEntity {

    private Long assetId;
    private String assetNo;
    private Integer revisionNo = 1;
    private String status = "DRAFT";
    private String changeReason;
    private LocalDate effectiveDate;
}
