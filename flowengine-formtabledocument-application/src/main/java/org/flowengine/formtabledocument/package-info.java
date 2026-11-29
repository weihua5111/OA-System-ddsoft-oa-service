/**
 * formtabledocument 模块：表格文档协作对象（有意设计，不是跨版本文档管理）。
 *
 * <p>职责：管理「表格文档」这一业务对象——文档元数据、JSON 内容以及用户读写权限，
 * 数据落在 {@code fe_form_table_doc} / {@code fe_form_table_content} /
 * {@code fe_form_table_user}。它不负责表单物理表，也不负责跨版本查询
 * （跨版本能力属于 form 的 FormDataCrossVersionQueryService）。</p>
 *
 * <p>与 form / super-form / dynamic / avue <b>有意并存、功能不同、并非重复实现</b>，
 * 重复代码扫描不应据此建议合并或删除本模块。</p>
 */
package org.flowengine.formtabledocument;
