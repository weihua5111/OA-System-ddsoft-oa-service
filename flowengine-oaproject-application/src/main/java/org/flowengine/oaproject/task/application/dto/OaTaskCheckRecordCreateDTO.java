package org.flowengine.oaproject.task.application.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * 定时检查记录创建入参
 *
 * <p>20261023-chenweihua：一次检查只追加记录、不覆盖历史；
 * checkDate 为空取当天，保存后服务层会按检查周期顺延下一次的 next_check_date。
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskCheckRecordCreateDTO(
        @NotNull Long checkItemId,
        /** 检查日期 yyyy-MM-dd，为空取当天 */
        String checkDate,
        /** 检查结果说明 */
        String result,
        /** 本次检查是否通过 0否 1是 */
        @NotNull @Min(0) @Max(1) Integer finished
) {
}
