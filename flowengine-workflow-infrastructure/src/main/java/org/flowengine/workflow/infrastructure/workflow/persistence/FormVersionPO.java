package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 表单版本历史持久化对象 - 对应 fe_wf_form_version 表
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@TableName("fe_wf_form_version")
public class FormVersionPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 表单ID */
    private Long formId;

    /** 版本号 */
    private Integer version;

    /** 表单JSON配置 */
    private String json;

    /** 版本说明 */
    private String versionNote;

    /** 创建人 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;
}
