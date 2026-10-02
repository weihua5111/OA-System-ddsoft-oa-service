package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.admin.domain.model.business.entity.PersonalConfigEntity;

/**
 * 个人设置-系统配置 KV Mapper
 *
 * @author ChenWeihua
 */
@Mapper
public interface PersonalConfigMapper extends BaseMapper<PersonalConfigEntity> {
}