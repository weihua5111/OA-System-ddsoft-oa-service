package org.flowengine.community.domain.service.oa;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.community.domain.vo.WorkSpecialVO;

import java.util.List;
import java.util.Map;

/**
 * 办事专题管理服务接口（Domain Service）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaWorkSpecialDomainService {

    IPage<WorkSpecialVO> findWorkSpecialPage(Map<String, Object> query);

    IPage<WorkSpecialVO> findAllWorkSpecialPage(int pageNo, int pageSize);

    WorkSpecialVO findWorkSpecialById(String id);

    List<WorkSpecialVO> findAllWorkSpecial();

    String createWorkSpecial(Map<String, Object> data, String userId);

    void updateWorkSpecial(Map<String, Object> data, String userId);

    void deleteWorkSpecial(String id, String userId);

    long getWorkSpecialCount();
}
