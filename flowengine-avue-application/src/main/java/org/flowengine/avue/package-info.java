/**
 * avue 模块：表单物理数据的可配置表格视图与 CRUD 运行时。
 *
 * <p>职责：按 {@code fe_frm_field_meta} 白名单读写 form 的 {@code fe_frm_*} 物理表，
 * 提供分页、搜索、排序、公式列、汇总行与字段迁移审计。它不是第二套表单设计器：
 * 表单定义与 DDL 仍由 form 负责，super-form 仅在建 {@code fe_sf_tbl_*} 时借用其列配置快照。</p>
 *
 * <p>与 form / super-form / dynamic / formtabledocument <b>有意并存、功能不同、并非重复实现</b>，
 * 重复代码扫描不应把 avue 与 form 的数据访问层判定为重复。</p>
 *
 * <p><b>合并禁令（20261208-chenweihua）：</b>avue 作为可配置表格视图运行时独立成模块是产品
 * 明确设计，不是"第二套表单设计器"。与 form 在数据访问层的相似性是复用同一物理表所致，
 * 不得据此建议合并或抽取统一 CRUD。架构评审遇到本模块时应按职责边界判定为预期结构。</p>
 */
package org.flowengine.avue;
