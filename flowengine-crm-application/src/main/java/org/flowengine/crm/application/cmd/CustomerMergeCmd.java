package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 客户合并入参（契约 §4.1 POST /crm/customer/merge）。
 * 20261026-chenweihua：sourceIds 是「被合并掉的一方」，targetId 是保留的一方；
 * 方向弄反会静默吃掉真正想保留的客户，故在应用层显式校验 targetId 不在 sourceIds 内。
 */
@Data
public class CustomerMergeCmd implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 保留的目标客户主键 */
    private Long targetId;

    /** 被合并的源客户主键集合 */
    private List<Long> sourceIds;
}
