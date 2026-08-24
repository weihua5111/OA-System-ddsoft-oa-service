package org.flowengine.filemanager.infrastructure.filemanager.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20260603-Excel单元格位置表
 * 对应j系统 hao_file_manager_excel_cell_position
 */
@Data
@TableName("fe_excel_cell_position")
public class FeExcelCellPositionPO implements Serializable {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 唯一标识（通常是文件ID+单元格标识的组合）
     */
    private String uniqueId;

    /**
     * 文件编号
     */
    private String fileNum;

    /**
     * 工作表名称
     */
    private String sheetName;

    /**
     * 单元格列标识
     */
    private String cellColmn;

    /**
     * 单元格行号
     */
    private Integer cellRowNum;

    /**
     * 单元格值
     */
    private String cellValue;

    /**
     * 备注
     */
    private String remark;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    @TableLogic
    private String delFlag;

    private String tenantCode;
}
