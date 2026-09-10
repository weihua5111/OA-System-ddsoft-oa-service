package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 表单宏持久化对象，对应 fe_wf_form_macro
 *
 * 开发时间：2026-09-11
 * 作者：chenweihua
 */
@Data
@TableName("fe_wf_form_macro")
public class FormMacroPO {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String macroId;
    private String name;
    private String type;
    private String formula;
    private String configJson;
    private String previewHtml;
    private Integer status;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
