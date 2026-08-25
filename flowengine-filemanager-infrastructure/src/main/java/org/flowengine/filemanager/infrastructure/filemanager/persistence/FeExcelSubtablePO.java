package org.flowengine.filemanager.infrastructure.filemanager.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20260603-Excel子表配置表
 * 对应j系统 hao_file_manager_excel_subtable
 */
@Data
@TableName("fe_excel_subtable")
public class FeExcelSubtablePO implements Serializable {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 文件ID
     */
    private String fileId;

    /**
     * Excel列标识
     */
    private String excelColumn;

    /**
     * 起始行号
     */
    private Integer startNum;

    /**
     * 结束行号
     */
    private Integer endNum;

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
