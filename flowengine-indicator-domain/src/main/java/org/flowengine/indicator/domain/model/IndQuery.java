package org.flowengine.indicator.domain.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 20261115-chenweihua
 * 读端点统一查询参数（契约 DsQuery）。全部可空：不传 page/pageSize 返回全量（与演示层一致），
 * sort/order 缺省按 sort_no 升序。字段名与前端 GET params 一一对应，Spring 自动绑定。
 */
@Data
@Schema(description = "指标监测读端点查询参数")
public class IndQuery {

    private String id;

    private String domain;

    private String status;

    private String monitorStatus;

    /** 模糊搜索：name/code/dept 小写包含 */
    private String q;

    private String unitId;

    private String indicatorId;

    private String level;

    private String nature;

    private String type;

    /** 页码（从 1 起） */
    private Integer page;

    private Integer pageSize;

    /** 排序字段（IndicatorRow 的任意键，含 derive.* 不支持——前端只排字典字段） */
    private String sort;

    /** asc / desc */
    private String order;

    /** 口径名称（查口径版本用，契约 cid 按口径名称匹配） */
    private String cid;

    /** 粒度：月/季/年 */
    private String grain;
}