package org.flowengine.hr.application.core.service;

import org.flowengine.hr.domain.core.projection.HrPostView;

import java.util.List;

/**
 * 岗位只读投影应用服务接口（资源 post）。
 * 20261117-chenweihua：岗位主数据真源 sys_post，人事侧只读无写端点（写属系统管理域）。
 */
public interface HrPostProjectionService {

    /** 岗位列表（keyword 名称/编码模糊，status 精确；按 post_sort 排序） */
    List<HrPostView> list(String keyword, String status);
}