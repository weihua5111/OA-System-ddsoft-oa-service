package org.flowengine.admin.domain.model.business.special.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 专题资料文件实体
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("oa_special_data_file")
public class SpecialDataFilePO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 专题ID */
    private String specialId;

    /** 文件名称 */
    private String fileName;

    /** 文件路径 */
    private String filePath;

    /** 文件大小 */
    private Long fileSize;

    /** 文件类型 */
    private String fileType;

    /** 排序号 */
    private Integer sortOrder;

    /** 专题类型: service-服务专题, work-办事专题, app-应用专题 */
    private String specialType;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableLogic
    private String delFlag;
}
