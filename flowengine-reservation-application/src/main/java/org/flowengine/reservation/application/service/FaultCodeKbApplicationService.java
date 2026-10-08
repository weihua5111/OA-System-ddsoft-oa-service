package org.flowengine.reservation.application.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.reservation.api.vo.PageResultVO;
import org.flowengine.reservation.domain.entity.FeRsvFaultCode;
import org.flowengine.reservation.domain.entity.FeRsvKb;
import org.flowengine.reservation.domain.entity.FeRsvSlaPolicy;
import org.flowengine.reservation.domain.repository.FeRsvFaultCodeRepository;
import org.flowengine.reservation.domain.repository.FeRsvKbRepository;
import org.flowengine.reservation.domain.repository.FeRsvSlaPolicyRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 故障分类树与知识库应用服务。
 * 20261007-chenweihua：报修单据选故障码这一步同时定下走哪档 SLA，
 * 因此故障码的默认 SLA 与知识库关联放在同一个服务里，共用一次查询上下文。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FaultCodeKbApplicationService {

    private final FeRsvFaultCodeRepository faultCodeRepository;
    private final FeRsvKbRepository kbRepository;
    private final FeRsvSlaPolicyRepository slaPolicyRepository;

    /** 知识库按故障码取关联条目的默认条数 */
    private static final int DEFAULT_KB_LIMIT = 10;
    /** 取关联条目的条数上限：给一个故障码挂 500 条知识库时详情页一次全拉会卡住 */
    private static final int MAX_KB_LIMIT = 50;
    /** 故障分类树深度上限：超过这个深度说明配错了，当环处理 */
    private static final int MAX_TREE_DEPTH = 8;

    // ===== 故障分类树 =====

    /**
     * 列出全部分类（平铺），由调用方/前端组装成树。
     *
     * <p>刻意不在后端组树：树的形态是前端渲染关注点（缩进、展开态、虚拟滚动），
     * 后端组好反而要再加一层 DTO 把 id 改名，且下次前端要改渲染还得回来改后端。
     * 顺序已按 parentId/sort/id 排好，前端插进 map 即可。
     */
    public List<FeRsvFaultCode> listTree() {
        return faultCodeRepository.listAll();
    }

    /** 按编码查（唯一） */
    public FeRsvFaultCode detailByCode(String code) {
        return code == null || code.isBlank() ? null : faultCodeRepository.selectByCode(code);
    }

    /**
     * 查祖先链（含自身），由近及远。
     *
     * <p>用于「故障码面包屑」与 SLA 兜底：子码没配 SLA 时沿祖先找，
     * 这是运营的实际期待——配了三级码的 SLA 后，四级码下的小类不必逐个再配一遍。
     *
     * <p>全表在内存里走：故障码是低基数配置（几百行），一次装载后
     * 顺着 parentId 指针上行是纯内存操作。若改成逐层查库，
     * 四级分类的一次面包屑就是 4 次往返，且 resolveSla 会再乘一遍。
     */
    public List<FeRsvFaultCode> listAncestors(Long faultCodeId) {
        return buildAncestorChain(faultCodeId, indexAll());
    }

    /** 全量装载故障码并按 id 建索引 */
    private Map<Long, FeRsvFaultCode> indexAll() {
        Map<Long, FeRsvFaultCode> all = new HashMap<>();
        for (FeRsvFaultCode item : faultCodeRepository.listAll()) {
            all.put(item.getId(), item);
        }
        return all;
    }

    /**
     * 顺着 parentId 上行找祖先链。
     *
     * <p>visited 兼作环检测：数据被改坏出现环时（a→b→a），
     * 没有它会一直走到栈溢出，整条请求失败而不是返回部分结果。
     */
    private List<FeRsvFaultCode> buildAncestorChain(Long faultCodeId, Map<Long, FeRsvFaultCode> all) {
        List<FeRsvFaultCode> chain = new ArrayList<>();
        if (faultCodeId == null) {
            return chain;
        }
        Set<Long> visited = new LinkedHashSet<>();
        FeRsvFaultCode current = all.get(faultCodeId);
        while (current != null && visited.add(current.getId())) {
            chain.add(current);
            current = current.getParentId() == null ? null : all.get(current.getParentId());
        }
        if (chain.size() > MAX_TREE_DEPTH) {
            log.warn("故障码祖先链超过深度上限，疑似数据成环 faultCodeId={} length={}",
                    faultCodeId, chain.size());
        }
        return chain;
    }

    /**
     * 解析该故障码实际生效的 SLA 策略。
     *
     * <p>沿祖先链自下而上找第一个配了 default_sla_id 的：
     * 越具体的码越优先于越宽泛的码，否则给一个具体故障配的紧急时限会被上级分类覆盖。
     *
     * @param faultCodeId 故障码主键
     * @return SLA 策略，无任何配置返回 null
     */
    public FeRsvSlaPolicy resolveSla(Long faultCodeId) {
        // 一次装载后顺链找，避免每个祖先都重新 listAll 一遍
        for (FeRsvFaultCode code : buildAncestorChain(faultCodeId, indexAll())) {
            if (code.getDefaultSlaId() != null) {
                FeRsvSlaPolicy policy = slaPolicyRepository.selectById(code.getDefaultSlaId());
                if (policy != null) {
                    return policy;
                }
                // 配的策略已被删除：继续往上找，而不是当作没配，
                // 否则删掉一条策略会让所有引用它的故障码突然失去时限
                log.warn("故障码默认 SLA 指向的策略不存在，继续向父级查找 faultCodeId={} code={} slaId={}",
                        code.getId(), code.getCode(), code.getDefaultSlaId());
            }
        }
        return null;
    }

    /**
     * 保存故障码。
     *
     * <p>拒绝把自己挂到自己或子孙下面：那样会让祖先链变成环，
     * 而 listAncestors 只能靠深度上限硬停，面包屑会绕一圈回到自己。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long save(FeRsvFaultCode faultCode) {
        if (faultCode == null) {
            throw new ServiceException("故障分类不能为空");
        }
        if (faultCode.getCode() == null || faultCode.getCode().isBlank()) {
            throw new ServiceException("故障编码不能为空");
        }
        if (faultCode.getName() == null || faultCode.getName().isBlank()) {
            throw new ServiceException("故障名称不能为空");
        }
        if (faultCode.getId() != null && faultCode.getParentId() != null
                && faultCode.getParentId().equals(faultCode.getId())) {
            throw new ServiceException("上级分类不能是自己");
        }
        if (faultCode.getId() != null && faultCode.getParentId() != null) {
            // 复用同一份索引做环检测：把父链全展开，若某层出现自己则成环
            for (FeRsvFaultCode ancestor : buildAncestorChain(faultCode.getParentId(), indexAll())) {
                if (ancestor.getId().equals(faultCode.getId())) {
                    throw new ServiceException("上级分类不能是自己的下级，会形成环");
                }
            }
        }
        if (faultCode.getId() == null) {
            return faultCodeRepository.insert(faultCode);
        }
        faultCodeRepository.update(faultCode);
        return faultCode.getId();
    }

    /**
     * 逻辑删除故障码。
     *
     * <p>有子分类时拒绝删除：删掉父节点后子树就成了孤儿，
     * 而故障码表没有软链关系，孤儿数据在报表里彻底消失，比拒绝删除更难发现。
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        if (id == null) {
            throw new ServiceException("故障分类主键不能为空");
        }
        if (faultCodeRepository.hasChildren(id)) {
            throw new ServiceException("该分类下还有子分类，请先删除子分类");
        }
        faultCodeRepository.deleteById(id);
    }

    // ===== 知识库 =====

    /**
     * 按故障码取关联知识库条目。
     *
     * <p>同时带上祖先链上的条目：报修处理人遇到具体故障时，
     * 父类的通用处理步骤往往同样适用，只按当前码取会经常一条都查不到。
     *
     * @param faultCodeId 故障码主键
     * @param limit       最多条数
     * @return 知识库条目列表
     */
    public List<FeRsvKb> listKbForFault(Long faultCodeId, int limit) {
        int effective = limit <= 0 ? DEFAULT_KB_LIMIT : Math.min(limit, MAX_KB_LIMIT);
        List<FeRsvKb> result = new ArrayList<>();
        Set<Long> seen = new LinkedHashSet<>();
        for (FeRsvFaultCode code : buildAncestorChain(faultCodeId, indexAll())) {
            for (FeRsvKb kb : kbRepository.listByFaultCode(code.getId(), effective)) {
                if (seen.add(kb.getId())) {
                    result.add(kb);
                }
            }
            if (result.size() >= effective) {
                return result.subList(0, effective);
            }
        }
        return result;
    }

    /** 按主键查条目（含正文） */
    public FeRsvKb kbDetail(Long id) {
        return id == null ? null : kbRepository.selectById(id);
    }

    /**
     * 记一次浏览。
     *
     * <p>丢计数不影响业务判断，所以刻意不做先查后写：那样要多付一次读 + 一次写，
     * 且并发下必然互相覆盖。计数直接由数据库累加。
     */
    public void viewKb(Long id) {
        if (id != null) {
            kbRepository.increaseViewCount(id);
        }
    }

    /** 记一次「有用」 */
    public void markHelpful(Long id) {
        if (id != null) {
            kbRepository.increaseHelpfulCount(id);
        }
    }

    /**
     * 保存知识库条目。
     *
     * <p>标题必填但正文可以为空：现实中大量条目就是一句「重启试试」，
     * 强制填长正文只会让人绕开知识库、直接打电话问。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long saveKb(FeRsvKb kb) {
        if (kb == null) {
            throw new ServiceException("知识库条目不能为空");
        }
        if (kb.getTitle() == null || kb.getTitle().isBlank()) {
            throw new ServiceException("标题不能为空");
        }
        if (kb.getId() == null) {
            return kbRepository.insert(kb);
        }
        kbRepository.update(kb);
        return kb.getId();
    }

    /** 逻辑删除知识库条目 */
    public void deleteKb(Long id) {
        if (id == null) {
            throw new ServiceException("知识库条目主键不能为空");
        }
        kbRepository.deleteById(id);
    }

    /** 分页查知识库（管理页用，列全部条目，faultCodeId 留空表示不限） */
    public PageResultVO<FeRsvKb> pageKb(Integer pageNum, Integer pageSize, String status, String keyword) {
        int num = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int size = pageSize == null || pageSize < 1 ? 20 : Math.min(pageSize, 200);
        IPage<FeRsvKb> result = kbRepository.selectPage(new Page<>(num, size), null, status, keyword);
        return PageResultVO.of(result.getRecords(), result.getTotal(), num, size);
    }
}
