package org.flowengine.oaproject.task.application.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 成本台账新增入参（B-P4-02）
 *
 * @param createTaskId 任务ID
 * @param costType     成本类型 labor/material/outsourcing/other
 * @param amount       实际金额
 * @param estAmount    预估金额
 * @param currency     币种
 * @param description  描述
 * @param costDate     发生日期
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskCostCreateDTO(
        Long createTaskId,
        String costType,
        BigDecimal amount,
        BigDecimal estAmount,
        String currency,
        String description,
        LocalDate costDate
) {
}