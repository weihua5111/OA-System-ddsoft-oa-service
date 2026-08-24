package org.flowengine.infrastructure.notice.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.notice.domain.model.entity.SysNoticeModule;

import java.util.List;

/**
 * 20260328-陈伟华
 */
@Mapper
public interface SysNoticeModuleMapper extends BaseMapper<SysNoticeModule> {

    List<SysNoticeModule> findList(@Param("optionType") String optionType);

    boolean isExists(@Param("name") String name, @Param("code") String code,
                     @Param("optionType") String optionType);
}
