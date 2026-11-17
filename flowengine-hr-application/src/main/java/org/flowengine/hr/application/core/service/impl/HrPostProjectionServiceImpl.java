package org.flowengine.hr.application.core.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.hr.application.core.service.HrPostProjectionService;
import org.flowengine.hr.domain.core.projection.HrPostView;
import org.flowengine.hr.domain.core.repository.HrEmployeeProjectionRepository;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 岗位只读投影应用服务实现。
 * 20261117-chenweihua：岗位主数据真源 sys_post（实表无 del_flag 列），人事侧只读无写端点。
 */
@Service("hrPostProjectionService")
@RequiredArgsConstructor
public class HrPostProjectionServiceImpl implements HrPostProjectionService {

    private final HrEmployeeProjectionRepository projectionRepository;

    @Override
    public List<HrPostView> list(String keyword, String status) {
        return projectionRepository.selectPostList(keyword, status);
    }
}