package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * OA步骤配置持久化对象
 * 用于存储流程部署时系统提取的步骤信息，主要用于步骤排序和流程配置
 */
@Data
@TableName("fe_wf_oa_step")
public class OaStepPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 模型ID */
    private String modelid;

    /** 步骤ID */
    private String stepid;

    /** 步骤名称 */
    private String name;

    /** 排序号 */
    private Integer ordnum;

    /** 虚拟步骤ID */
    private Integer vstepid;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
