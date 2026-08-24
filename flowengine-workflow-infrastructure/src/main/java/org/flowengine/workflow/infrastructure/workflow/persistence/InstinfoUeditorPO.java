package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 文档编辑器内容 - 对应 oa_instinfo_ueditor 表
 */
@Data
@TableName("fe_wf_instinfo_ueditor")
public class InstinfoUeditorPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 流程实例ID */
    private String instId;

    /** 对象ID */
    private String objectId;

    /** 主键ID */
    private String mainKeyId;

    /** 编辑器类型 */
    private String editorType;

    /** 编辑器内容 */
    private String content;

    /** 版本号 */
    private Integer version;

    /** 创建人 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新人 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;
}
