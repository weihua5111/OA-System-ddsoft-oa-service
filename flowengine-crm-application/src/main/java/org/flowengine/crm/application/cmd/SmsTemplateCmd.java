package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 短信模板新增 / 修改入参（BP-07）。
 *
 * <p>20261102-chenweihua：原型《新建模板》短信档的表单是
 * 模板内容（必填，65 字上限）/ 选择分类 / 管理分类。
 */
@Data
public class SmsTemplateCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改时必填） */
    private Long id;

    /** 模板内容 */
    private String templateContent;

    /** 所属分类 id */
    private Long categoryId;
}
