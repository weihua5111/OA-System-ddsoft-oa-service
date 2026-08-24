package org.flowengine.admin.application.business.service;

import org.flowengine.admin.domain.model.business.entity.SysContractInfo;
import org.flowengine.admin.domain.model.business.entity.SysContractMember;

import java.util.List;

public interface SysContractService {

    List<SysContractInfo> list();

    List<SysContractInfo> listByPrincipal(Long principalId);

    SysContractInfo getById(Long id);

    String save(SysContractInfo contract);

    boolean deleteById(Long id);

    String generateNo();

    List<SysContractMember> listMembers(Long contractId);
}
