package org.flowengine.bi.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * BI导出任务实体
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("bi_export_task")
public class BiExportTask implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 任务ID */
    private Long id;

    /** 任务名称 */
    private String taskName;

    /** 报表ID */
    private Long reportId;

    /** 导出类型: excel/pdf/csv */
    private String exportType;

    /** JSON查询参数 */
    private String params;

    /** 文件路径 */
    private String filePath;

    /** 文件名称 */
    private String fileName;

    /** 文件大小(字节) */
    private Long fileSize;

    /** 状态: 1-生成中 2-成功 3-失败 */
    private Integer status;

    /** 错误信息 */
    private String errorMsg;

    /** 下载次数 */
    private Integer downloadCount;

    /** 用户ID */
    private Long userId;

    /** 用户名称 */
    private String userName;

    /** 过期时间 */
    private LocalDateTime expireTime;

    /** 创建者 */
    @TableField(fill = FieldFill.INSERT)
    private Long createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 删除标志: 0-存在 1-删除 */
    @TableLogic
    private String delFlag;

    /** 备注 */
    private String remark;
}
