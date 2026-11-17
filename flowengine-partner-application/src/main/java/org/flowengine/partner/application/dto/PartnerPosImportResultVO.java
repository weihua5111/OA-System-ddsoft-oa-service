package org.flowengine.partner.application.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * POS 文件解析出参（契约 04 卷 §4.4：{ total, success, errors: [{ row, reason }] }）。
 * 20261116-chenweihua：row 为物理行号（表头为第 1 行）；成功行不自动写激励交易流水
 * （契约未要求，§4.9 注明）；解析结果同时回写导入记录的统计列与状态。
 */
@Data
public class PartnerPosImportResultVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 数据行总数（不含表头） */
    private int total;

    /** 成功行数 */
    private int success;

    /** 错误行明细 */
    private List<RowError> errors;

    /** 错误行 */
    @Data
    public static class RowError implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        /** 物理行号（表头为第 1 行） */
        private int row;

        /** 错误原因 */
        private String reason;
    }
}