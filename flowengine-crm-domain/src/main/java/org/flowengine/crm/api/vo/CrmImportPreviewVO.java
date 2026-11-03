package org.flowengine.crm.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 导入预览结果（BP-06）。
 *
 * <p>20261102-chenweihua：这是向导第 2 步「数据预览」的返回 ——
 * 页面上要同时给出「正常多少条 / 异常多少条」和「异常提示（按行号）」。
 *
 * <p><b>「正常条数」与「异常条数」是两个口径，不要混</b>：
 * 一个文件里可能有 10 行，其中 2 行有错。
 * 正常条数是「这一批里没问题的行数」，异常条数是「有错的行数」，
 * 两者相加 = 总条数。
 * 至于「入库时到底写进去几条」是**第三个口径**（提交后才知道，
 * 因为入库还可能失败），所以单独放在 {@link CrmImportCommitVO} 里。
 *
 * <p><b>导入记录 id 在这里就返回</b>：第 3 步「导入数据」与第 4 步「导入记录」
 * 都要用到它，前端不必自己记。
 */
@Data
@Schema(description = "导入预览结果")
public class CrmImportPreviewVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 导入记录 id（第 3、4 步都要用它） */
    @JsonSerialize(using = ToStringSerializer.class)
    @Schema(description = "导入记录 id")
    private Long importId;

    /** 模块标识：customer / contact … */
    @Schema(description = "导入模块标识")
    private String module;

    /** 模块中文名 */
    @Schema(description = "导入模块名称")
    private String moduleName;

    /** 文件名 */
    @Schema(description = "导入文件名")
    private String fileName;

    /** 文件总行数（不含表头） */
    @JsonSerialize(using = CrmNumberSerializer.class)
    @Schema(description = "文件总行数")
    private Integer totalCount;

    /** 正常条数：这一批里没问题的行数 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    @Schema(description = "正常条数")
    private Integer normalCount;

    /** 异常条数：有错的行数 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    @Schema(description = "异常条数")
    private Integer abnormalCount;

    /** 异常提示（按行号）：[{row, field, message}] */
    @Schema(description = "异常提示（按行号）")
    private List<CrmImportErrorVO> errors;

    /** 预览行的数据（按模板表头顺序，与 {@link CrmImportTemplateVO#headers} 对齐） */
    @Schema(description = "预览行数据")
    private List<List<String>> previewRows;
}
