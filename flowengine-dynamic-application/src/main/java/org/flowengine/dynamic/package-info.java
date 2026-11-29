/**
 * dynamic 模块：动态表单元数据设计器（有意设计，不是 form 的第二套引擎）。
 *
 * <p>职责：维护 {@code fe_dynamic_table} / {@code fe_dynamic_attribute} /
 * {@code fe_dynamic_button} 三张元数据表，提供通用数据接口骨架；数据表与 form 的
 * {@code fe_frm_*} 物理表、DDL 引擎完全无关。</p>
 *
 * <p>与 form / super-form / formtabledocument / avue <b>有意并存、边界不同</b>，
 * 不可把动态表元数据当作表单物理表，也不应在重复代码治理中合并本模块。</p>
 */
package org.flowengine.dynamic;
