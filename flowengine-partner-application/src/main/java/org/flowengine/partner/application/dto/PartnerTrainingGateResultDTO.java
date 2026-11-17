package org.flowengine.partner.application.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 培训闸门判定结果（契约 05 卷 §5.5 闸门后端判定，training.ts GateResult 逐字）。
 * 20261116-chenweihua：passed 是否通过；reasons 未通过原因（通过为空列表）。
 */
@Data
@Accessors(chain = true)
public class PartnerTrainingGateResultDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 是否通过闸门 */
    private Boolean passed;

    /** 未通过原因（通过为空列表） */
    private List<String> reasons;
}