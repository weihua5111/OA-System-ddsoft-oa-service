package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
/**
 * ExcelCellPosition（domain 模型）。
 *
 * <p>字段严格对齐 infrastructure 的 FeExcelCellPositionPO，保证直接序列化时 JSON 形状不变。</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExcelCellPosition {

    private Long id;
    private String uniqueId;
    private String fileNum;
    private String sheetName;
    private String cellColmn;
    private Integer cellRowNum;
    private String cellValue;
    private String remark;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private String tenantCode;
}
