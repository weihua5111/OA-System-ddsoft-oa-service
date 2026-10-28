package org.flowengine.crm.application.cmd;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.List;
import java.util.Map;

/**
 * 全量导出任务入参（契约 §4.5 导出记录 + 原型「导出处理中」）。
 *
 * <p>20261026-chenweihua：导出是**异步任务** —— 后端建一条 processing 记录就返回 id，
 * 文件在后台线程池里生成，前端轮询进度。所以这里的入参只描述「导什么」，
 * 不描述「导出了多少条」：条数由导出任务回填，前端传什么落什么的话，
 * 记录里的条数与文件里的行数就对不上。
 *
 * <p><b>query 原样透传</b>：前端把列表页当前的筛选条件原样送过来，
 * 服务端按模块映射成该模块的 Query 对象再查 —— 导出的范围必须与用户看到的列表一致。
 */
@Data
@Accessors(chain = true)
public class CrmExportCmd {

    /** 导出模块：customer / lead / contact / opportunity / order / payment … */
    private String module;

    /** 列表当前的筛选条件，原样透传给该模块的 Query */
    private Map<String, Object> query;

    /** 导出列（前端当前列设置的结果），key 与实体属性名一致 */
    private List<CrmExportColumn> columns;

    /** 导出文件名；为空时服务端按模块与时间生成 */
    private String fileName;
}
