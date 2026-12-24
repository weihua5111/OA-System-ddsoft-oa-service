package org.flowengine.system.service;

import org.flowengine.system.domain.bo.SysConfigBo;
import org.flowengine.system.domain.vo.SysConfigVersionVo;

import java.util.List;

/** 参数配置 Action 端口：传统页面、AI 与 Agent 共用同一实现。 */
public interface ConfigGovernanceActionPort {
    void createConfig(SysConfigBo bo, boolean aiOriginated, String confirmToken);
    void updateConfig(SysConfigBo bo, boolean aiOriginated, String confirmToken);
    void deleteConfigs(List<Long> configIds);
    List<SysConfigVersionVo> listVersions(Long configId);
    void rollback(Long versionId, boolean aiOriginated, String confirmToken);
}