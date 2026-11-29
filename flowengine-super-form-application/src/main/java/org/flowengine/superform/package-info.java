/**
 * super-form 模块：表单组合编排层（有意设计，不是 form 的重复实现）。
 *
 * <p>职责：把「普通表单 + avue 表格 + 业务 tab」编排成一个超级表单配置与实例，
 * 管理实例状态与协作。主表数据复用 form 的 {@code fe_frm_*} 物理表，
 * 本模块实体只持有 {@code biz_key}；表格行数据落在专属 {@code fe_sf_tbl_<configId>}。</p>
 *
 * <p>对 avue 的依赖仅发生在建表瞬间（读取列配置快照），不自建表单设计器或第二套表单引擎。
 * 与 form / dynamic / formtabledocument / avue 是<b>有意并存的不同功能</b>，
 * 重复代码扫描不应将其判定为重复实现。</p>
 */
package org.flowengine.superform;
