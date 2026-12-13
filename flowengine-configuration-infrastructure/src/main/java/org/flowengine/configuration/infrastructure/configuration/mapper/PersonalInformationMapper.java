package org.flowengine.configuration.infrastructure.configuration.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.configuration.domain.model.configuration.entity.PersonalInformation;
import org.flowengine.configuration.infrastructure.configuration.persistence.PersonalInformationPO;

/**
 * 个人信息 Mapper 接口
 */
@Mapper
public interface PersonalInformationMapper extends BaseMapper<PersonalInformationPO> {

    /**
     * 根据用户ID查询
     */
    PersonalInformation selectByUserId(@Param("userId") String userId);
}
