package org.flowengine.common.system.service.impl;

import org.flowengine.common.system.domain.SysSocial;
import org.flowengine.common.system.domain.bo.SysSocialBo;
import org.flowengine.common.system.domain.vo.SysSocialVo;
import org.flowengine.common.system.service.ISysSocialService;

import java.util.List;

/**
 * System social service implementation (FlowEngine 桥接桩)
 *
 * <p>此类为 FlowEngine 系统的 Social 服务桩实现，仅用于编译兼容性。
 * 实际的 Social 服务由 flowengine-system 模块提供，本类不注册为 Spring Bean。
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class SysSocialServiceImpl implements ISysSocialService {

    @Override
    public SysSocial selectSocialById(Long socialId) {
        return null;
    }

    @Override
    public SysSocial selectSocialByType(String socialType) {
        return null;
    }

    @Override
    public List<SysSocial> selectSocialList(SysSocialBo social) {
        return List.of();
    }

    @Override
    public int insertSocial(SysSocial social) {
        return 0;
    }

    @Override
    public int updateSocial(SysSocial social) {
        return 0;
    }

    @Override
    public int deleteSocialById(Long socialId) {
        return 0;
    }

    @Override
    public List<SysSocialVo> selectByAuthId(String authId) {
        return List.of();
    }

    @Override
    public List<SysSocialVo> queryList(SysSocialBo bo) {
        return List.of();
    }

    @Override
    public int insertByBo(SysSocialBo bo) {
        return 0;
    }

    @Override
    public int updateByBo(SysSocialBo bo) {
        return 0;
    }

    @Override
    public boolean deleteWithValidById(Long socialId) {
        return false;
    }
}
