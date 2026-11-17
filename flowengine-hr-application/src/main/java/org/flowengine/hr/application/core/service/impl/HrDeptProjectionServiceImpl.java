package org.flowengine.hr.application.core.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.hr.application.core.service.HrDeptProjectionService;
import org.flowengine.hr.domain.core.projection.HrDeptView;
import org.flowengine.hr.domain.core.repository.HrEmployeeProjectionRepository;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 部门只读投影应用服务实现。
 * 20261117-chenweihua：部门主数据真源 sys_dept，人事侧只读无写端点；部门量级小，全量列表前端组树。
 */
@Service("hrDeptProjectionService")
@RequiredArgsConstructor
public class HrDeptProjectionServiceImpl implements HrDeptProjectionService {

    private final HrEmployeeProjectionRepository projectionRepository;

    @Override
    public List<HrDeptView> list(String keyword, String status) {
        return projectionRepository.selectDeptList(keyword, status);
    }
}