package org.flowengine.im.domain.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.im.domain.model.entity.ImSensitiveWord;

import java.util.List;

/**
 * IM敏感词Repository
 *
 * @author FlowEngine
 * @date 2026-09-12
 */
@Mapper
public interface ImSensitiveWordRepository extends BaseMapper<ImSensitiveWord> {

    /**
     * 查询所有启用的敏感词
     */
    List<ImSensitiveWord> findAllEnabled();
}
