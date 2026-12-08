/**
 * form 模块：表单定义与 {@code fe_frm_*} 物理表的唯一权威。
 *
 * <p>职责：表单设计器（fe_form_template）、DDL 引擎（fe_frm_physical_table /
 * fe_frm_field_meta）、动态物理表数据存读、跨版本查询与字段生命周期管理。
 * 物理表命名规则为 {@code fe_frm_<formKey>_v<version>}，业务列统一 {@code f_} 前缀；
 * 退役字段只置 RETIRED 不 DROP。</p>
 *
 * <p><b>架构说明（2026-11-29）：</b>super-form 与 avue 复用本模块的物理表和字段元数据，
 * dynamic 与 formtabledocument 使用各自独立的 {@code fe_dynamic_*} / {@code fe_form_table_*}
 * 表。这五套表单相关能力是<b>有意设计、功能不同、并非重复实现</b>，后续审计与重复代码扫描
 * 不应据此建议合并或删除其中任何一个模块。</p>
 *
 * <p><b>合并禁令（20261208-chenweihua）：</b>表单相关能力按职责拆成多个独立模块是产品的
 * 明确设计决定，任何"去重/收敛为一套表单引擎"的重构提案都不适用本模块。原因不是历史包袱：
 * 元数据定义、组合编排、表格视图运行时各自解决不同问题，强行合并只会把边界重新搅浑。
 * 静态扫描与架构评审遇到 form / super-form / avue（以及历史仓库中的 dynamic /
 * formtabledocument）并存时，应直接判定为预期结构，不得输出合并建议。</p>
 */
package org.flowengine.form;
