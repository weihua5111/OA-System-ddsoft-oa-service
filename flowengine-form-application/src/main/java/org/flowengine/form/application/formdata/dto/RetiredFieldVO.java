package org.flowengine.form.application.formdata.dto;

import lombok.Data;

/**
 * 20261013-chenweihua: 退役字段 VO（清单 B1 / F1.5）
 *
 * <p>供 B5「同名字段关联」对话框使用：用户新建一个字段时，
 * 列出历史上同名/相近的已退役字段，让用户决定「关联旧字段」还是「新建独立字段」。</p>
 *
 * <p><b>recordCount 的意义</b>：告诉用户这个退役字段里还剩多少历史数据。
 * 0 行 ⇒ 关联它没有任何数据风险；上万行 ⇒ 关联后这些数据会突然出现在新表单里，
 * 用户需要先想清楚。这是让人做决策的信息，不是装饰。</p>
 *
 * @author chenweihua
 */
@Data
public class RetiredFieldVO {

    /** 表单 key */
    private String formKey;

    /** 表单版本 */
    private Integer formVersion;

    /** 前端字段名（form-create 的 field，如 Fabc123） */
    private String fieldName;

    /** 组件标题（如「备注」） */
    private String title;

    /** 物理列名（如 f_Fabc123） */
    private String dbColumn;

    /** 物理列类型（如 VARCHAR(255)） */
    private String dbType;

    /** 生命周期，恒为 RETIRED */
    private String lifecycle;

    /** 该字段非空行数（供用户判断是否值得关联） */
    private Integer recordCount;

    /** 记录创建时间（ISO 8601 字符串） */
    private String createTime;
}
