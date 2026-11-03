package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 邮件模板新增 / 修改入参（BP-07）。
 *
 * <p>20261102-chenweihua：原型《新建模板》邮件档的表单是
 * 模板标题（必填，20 字上限）/ 模板正文（富文本）/ 选择分类 / 管理分类。
 */
@Data
public class EmailTemplateCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改时必填） */
    private Long id;

    /** 模板标题 */
    private String templateTitle;

    /** 模板正文（富文本） */
    private String templateContent;

    /** 所属分类 id */
    private Long categoryId;
}
