package org.flowengine.common.system.service;

import org.flowengine.common.system.domain.SysSocial;
import org.flowengine.common.system.domain.bo.SysSocialBo;
import org.flowengine.common.system.domain.vo.SysSocialVo;

import java.util.List;

public interface ISysSocialService {

    SysSocial selectSocialById(Long socialId);

    SysSocial selectSocialByType(String socialType);

    List<SysSocial> selectSocialList(SysSocialBo social);

    int insertSocial(SysSocial social);

    int updateSocial(SysSocial social);

    int deleteSocialById(Long socialId);

    /**
     * 根据授权ID查询社交用户列表
     */
    List<SysSocialVo> selectByAuthId(String authId);

    /**
     * 查询社交用户列表（使用BO）
     */
    List<SysSocialVo> queryList(SysSocialBo bo);

    /**
     * 新增社交用户
     */
    int insertByBo(SysSocialBo bo);

    /**
     * 更新社交用户
     */
    int updateByBo(SysSocialBo bo);

    /**
     * 根据ID删除社交用户（带校验）
     */
    boolean deleteWithValidById(Long socialId);
}
