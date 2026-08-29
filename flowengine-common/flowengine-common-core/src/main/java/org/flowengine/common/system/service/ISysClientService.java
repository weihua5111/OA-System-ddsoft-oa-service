package org.flowengine.common.system.service;

import org.flowengine.common.system.domain.SysClient;
import org.flowengine.common.system.domain.bo.SysClientBo;

import java.util.List;

public interface ISysClientService {

    SysClient selectClientById(Long clientId);

    SysClient selectClientByKey(String clientKey);

    List<SysClient> selectClientList(SysClientBo client);

    int insertClient(SysClient client);

    int updateClient(SysClient client);

    int deleteClientById(Long clientId);
}
