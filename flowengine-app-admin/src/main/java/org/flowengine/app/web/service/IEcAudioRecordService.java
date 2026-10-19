package org.flowengine.app.web.service;

import org.flowengine.app.web.domain.bo.EcAudioRecordBo;
import org.flowengine.app.web.domain.vo.EcAudioRecordVo;

import java.util.List;

/**
 * 录音记录服务接口
 */
public interface IEcAudioRecordService {

    /** 查询当前用户录音列表，创建时间倒序 */
    List<EcAudioRecordVo> listByCurrentUser();

    /** 按 id 查询单条（限当前用户），不存在返回 null */
    EcAudioRecordVo getById(Long id);

    /** 新增录音记录 */
    boolean add(EcAudioRecordBo bo);

    /** 删除单条 */
    boolean delete(Long id);
}
