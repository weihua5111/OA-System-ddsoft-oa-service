package org.flowengine.hr.application.core.service;

import org.flowengine.hr.domain.core.projection.HrDeptView;

import java.util.List;

/**
 * 部门只读投影应用服务接口（资源 dept）。
 * 20261117-chenweihua：部门主数据真源 sys_dept，人事侧只读无写端点（写属系统管理域）。
 */
public interface HrDeptProjectionService {

    /** 部门列表（keyword 名称模糊，status 精确；按 parent_id/order_num 排序，前端组树） */
    List<HrDeptView> list(String keyword, String status);
}