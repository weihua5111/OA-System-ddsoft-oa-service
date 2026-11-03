package org.flowengine.crm.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;

import java.io.Serial;
import java.io.Serializable;

/**
 * 一行的校验错误（BP-06）。
 *
 * <p>20261102-chenweihua：行号用 Integer 而不是 Long ——
 * 行号最多几千，Long 序列化出来是字符串，前端还得 parseInt 一次。
 * 但**主键 id 必须用 Long + 字符串序列化**（雪花 ID 精度问题），
 * 两者不要混为一谈。
 *
 * <p><b>行号要显式挂 {@code CrmNumberSerializer}</b>：
 * 项目全局 Jackson 配置把所有 Number 序列化成字符串（存量模块的历史口径），
 * 而 CRM 契约附录 A.4 要求计数是 JSON number —— 不显式挂的话
 * 行号出来是 {@code "2"}，前端按数字比较会静默失效。
 */
@Data
@Schema(description = "导入行错误")
public class CrmImportErrorVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 行号（从 1 开始，与 Excel 里看到的行号一致） */
    @JsonSerialize(using = CrmNumberSerializer.class)
    @Schema(description = "行号")
    private Integer row;

    /** 出错的业务字段名 */
    @Schema(description = "业务字段名")
    private String field;

    /** 人话提示 */
    @Schema(description = "错误提示")
    private String message;

    /**
     * 严重级别：error 致命（该行不入库）/ warning 提醒（该行仍会入库）。
     *
     * <p>20261102-chenweihua：同名冲突是 warning —— 原型说「如果继续导入将会更新这条客户的数据」，
     * 这行照导，只是提醒用户它会覆盖谁。
     */
    @Schema(description = "严重级别：error / warning")
    private String severity;
}
