package org.flowengine.infrastructure.persistence.converter;

import org.flowengine.domain.readmodel.user.UserReadModel;
import org.flowengine.domain.service.dto.SysUserDTO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.Named;

/**
 * 用户读模型转换器
 *
 * @author 陈伟华
 */
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface UserConverter {

    @Mapping(target = "userId", source = "userId")
    @Mapping(target = "userName", source = "userName")
    @Mapping(target = "nickName", source = "nickName")
    @Mapping(target = "phonenumber", source = "phonenumber")
    @Mapping(target = "deptId", ignore = true)
    @Mapping(target = "deptName", ignore = true)
    @Mapping(target = "userType", ignore = true)
    @Mapping(target = "email", ignore = true)
    @Mapping(target = "sex", ignore = true)
    @Mapping(target = "avatar", ignore = true)
    @Mapping(target = "password", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "tenantId", ignore = true)
    @Mapping(target = "roles", ignore = true)
    SysUserDTO toDTO(UserReadModel model);
}
