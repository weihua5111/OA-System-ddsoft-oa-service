package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 文档编辑器印章 - 对应 oa_instinfo_ueditor_stamp 表
 */
@Data
@TableName("fe_wf_instinfo_ueditor_stamp")
public class InstinfoUeditorStampPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 流程实例ID */
    private String instId;

    /** 步骤ID */
    private String stepId;

    /** 对象ID */
    private String objectId;

    /** 主键ID */
    private String mainKeyId;

    /** 印章类型 */
    private String stampType;

    /** 印章URL */
    private String stampUrl;

    /** 印章X坐标 */
    private Double positionX;

    /** 印章Y坐标 */
    private Double positionY;

    /** 印章宽度 */
    private Double width;

    /** 印章高度 */
    private Double height;

    /** 旋转角度 */
    private Double rotation;

    /** 签署人 */
    private String signer;

    /** 签署时间 */
    private LocalDateTime signTime;

    /** 创建人 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;
}
