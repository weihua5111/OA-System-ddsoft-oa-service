package org.flowengine.hr.application.payroll.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.hr.application.core.support.HrDates;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.application.payroll.query.HrSalaryProfileVersionQuery;
import org.flowengine.hr.application.payroll.service.HrSalaryProfileVersionApplicationService;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.payroll.entity.HrSalaryProfileVersion;
import org.flowengine.hr.domain.payroll.repository.HrSalaryProfileVersionRepository;
import org.springframework.stereotype.Service;

/**
 * 定薪版本应用服务实现（只读）。
 * 20261117-chenweihua：版本链由 salaryProfile 定薪/调薪内部 appendVersion 生成（仓储 insert 服务内部用），
 * 本服务无写端点——防绕过档案 currentVersionId 推导直改版本链；版本链抽屉按 profileId 分页取链
 * （仓储 selectByProfileId effect_date 倒序+id 倒序，最新生效在前）。
 */
@Service("hrSalaryProfileVersionApplicationService")
@RequiredArgsConstructor
public class HrSalaryProfileVersionApplicationServiceImpl implements HrSalaryProfileVersionApplicationService {

    private final HrSalaryProfileVersionRepository salaryProfileVersionRepository;

    private static final String NOT_FOUND = "定薪版本不存在或已删除";

    @Override
    public PageResult<HrSalaryProfileVersion> page(int pageNum, int pageSize, HrSalaryProfileVersionQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrSalaryProfileVersion condition = new HrSalaryProfileVersion();
        if (query != null) {
            condition.setProfileId(query.getProfileId());
            condition.setEffectDate(HrDates.parse(query.getEffectDate(), "生效"));
            condition.setSourceDoc(query.getSourceDoc());
        }
        return salaryProfileVersionRepository.selectPage(num, size, condition);
    }

    @Override
    public HrSalaryProfileVersion detail(Long id) {
        if (id == null) {
            throw new ServiceException("定薪版本 id 不能为空");
        }
        HrSalaryProfileVersion exist = salaryProfileVersionRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }
}
