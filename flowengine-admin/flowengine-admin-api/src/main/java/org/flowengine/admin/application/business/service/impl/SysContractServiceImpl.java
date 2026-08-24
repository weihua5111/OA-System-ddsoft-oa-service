package org.flowengine.admin.application.business.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.SysContractService;
import org.flowengine.admin.domain.model.business.entity.SysContractInfo;
import org.flowengine.admin.domain.model.business.entity.SysContractMember;
import org.flowengine.admin.infrastructure.business.mapper.SysContractInfoMapper;
import org.flowengine.admin.infrastructure.business.mapper.SysContractMemberMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class SysContractServiceImpl implements SysContractService {

    private final SysContractInfoMapper contractMapper;
    private final SysContractMemberMapper memberMapper;

    @Override
    public List<SysContractInfo> list() {
        return contractMapper.selectAll();
    }

    @Override
    public List<SysContractInfo> listByPrincipal(Long principalId) {
        return contractMapper.selectByPrincipal(principalId);
    }

    @Override
    public SysContractInfo getById(Long id) {
        return contractMapper.selectById(id);
    }

    @Override
    @Transactional
    public String save(SysContractInfo contract) {
        if (contract.getId() == null) {
            contractMapper.insert(contract);
        } else {
            contractMapper.updateById(contract);
        }
        return "保存成功";
    }

    @Override
    @Transactional
    public boolean deleteById(Long id) {
        return contractMapper.deleteById(id) > 0;
    }

    @Override
    public String generateNo() {
        return "HT" + System.currentTimeMillis();
    }

    @Override
    public List<SysContractMember> listMembers(Long contractId) {
        return memberMapper.selectByContractId(contractId);
    }
}
