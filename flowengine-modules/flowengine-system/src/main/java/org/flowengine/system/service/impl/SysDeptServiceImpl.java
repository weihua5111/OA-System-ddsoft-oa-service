package org.flowengine.system.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.convert.Convert;
import cn.hutool.core.lang.tree.Tree;
import cn.hutool.core.util.ObjectUtil;
import java.security.SecureRandom;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.constant.CacheNames;
import org.flowengine.common.core.constant.SystemConstants;
import org.flowengine.common.core.domain.dto.DeptDTO;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.service.DeptService;
import org.flowengine.common.core.utils.*;
import org.flowengine.common.mybatis.core.page.PageQuery;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.common.mybatis.helper.DataBaseHelper;
import org.flowengine.common.redis.utils.CacheUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysDept;
import org.flowengine.system.domain.SysRole;
import org.flowengine.system.domain.SysUser;
import org.flowengine.system.domain.bo.SysDeptBo;
import org.flowengine.system.domain.vo.SysDeptVo;
import org.flowengine.system.mapper.SysDeptMapper;
import org.flowengine.system.mapper.SysRoleMapper;
import org.flowengine.system.mapper.SysUserMapper;
import org.flowengine.system.service.ISysDataScopeService;
import org.flowengine.system.service.ISysDeptService;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * 部门管理 服务实现
 *
 * @author 陈伟华
 */
@RequiredArgsConstructor
@Service
public class SysDeptServiceImpl implements ISysDeptService, DeptService {

    private final SysDeptMapper baseMapper;
    private final SysRoleMapper roleMapper;
    private final SysUserMapper userMapper;
    // 【2026-08-09 缓存一致】用于同步刷新"部门及以下权限"缓存（SYS_DEPT_AND_CHILD）
    private final ISysDataScopeService dataScopeService;

    /**
     * 分页查询部门管理数据
     *
     * @param dept      部门信息
     * @param pageQuery 分页对象
     * @return 部门信息集合
     */
    @Override
    public TableDataInfo<SysDeptVo> selectPageDeptList(SysDeptBo dept, PageQuery pageQuery) {
        Page<SysDeptVo> page = baseMapper.selectPageDeptList(pageQuery.build(), buildQueryWrapper(dept));
        return TableDataInfo.build(page);
    }

    /**
     * 查询部门管理数据
     *
     * @param dept 部门信息
     * @return 部门信息集合
     */
    @Override
    public List<SysDeptVo> selectDeptList(SysDeptBo dept) {
        LambdaQueryWrapper<SysDept> lqw = buildQueryWrapper(dept);
        return baseMapper.selectDeptList(lqw);
    }

    /**
     * 查询部门树结构信息
     *
     * @param bo 部门信息
     * @return 部门树信息集合
     */
    @Override
    public List<Tree<Long>> selectDeptTreeList(SysDeptBo bo) {
        LambdaQueryWrapper<SysDept> lqw = buildQueryWrapper(bo);
        List<SysDeptVo> depts = baseMapper.selectDeptList(lqw);
        return buildDeptTreeSelect(depts);
    }

    private LambdaQueryWrapper<SysDept> buildQueryWrapper(SysDeptBo bo) {
        Map<String, Object> params = bo.getParams();
        LambdaQueryWrapper<SysDept> lqw = Wrappers.lambdaQuery();
        lqw.eq(SysDept::getDelFlag, SystemConstants.NORMAL);
        lqw.eq(ObjectUtil.isNotNull(bo.getDeptId()), SysDept::getDeptId, bo.getDeptId());
        lqw.eq(ObjectUtil.isNotNull(bo.getParentId()), SysDept::getParentId, bo.getParentId());
        lqw.like(StringUtils.isNotBlank(bo.getDeptName()), SysDept::getDeptName, bo.getDeptName());
        lqw.like(StringUtils.isNotBlank(bo.getDeptCategory()), SysDept::getDeptCategory, bo.getDeptCategory());
        lqw.eq(StringUtils.isNotBlank(bo.getStatus()), SysDept::getStatus, bo.getStatus());
        lqw.between(params.get("beginTime") != null && params.get("endTime") != null,
            SysDept::getCreateTime, params.get("beginTime"), params.get("endTime"));
        lqw.orderByAsc(SysDept::getAncestors);
        lqw.orderByAsc(SysDept::getParentId);
        lqw.orderByAsc(SysDept::getOrderNum);
        lqw.orderByAsc(SysDept::getDeptId);
        if (ObjectUtil.isNotNull(bo.getBelongDeptId())) {
            //部门树搜索
            lqw.and(x -> {
                List<Long> deptIds = baseMapper.selectDeptAndChildById(bo.getBelongDeptId());
                x.in(SysDept::getDeptId, deptIds);
            });
        }
        return lqw;
    }

    /**
     * 构建前端所需要下拉树结构
     *
     * @param depts 部门列表
     * @return 下拉树结构列表
     */
    @Override
    public List<Tree<Long>> buildDeptTreeSelect(List<SysDeptVo> depts) {
        if (CollUtil.isEmpty(depts)) {
            return CollUtil.newArrayList();
        }
        return TreeBuildUtils.buildMultiRoot(
            depts,
            SysDeptVo::getDeptId,
            SysDeptVo::getParentId,
            (node, treeNode) -> treeNode
                .setId(node.getDeptId())
                .setParentId(node.getParentId())
                .setName(node.getDeptName())
                .setWeight(node.getOrderNum())
                .putExtra("disabled", SystemConstants.DISABLE.equals(node.getStatus()))
        );
    }

    /**
     * 根据角色ID查询部门树信息
     *
     * @param roleId 角色ID
     * @return 选中部门列表
     */
    @Override
    public List<Long> selectDeptListByRoleId(Long roleId) {
        SysRole role = roleMapper.selectById(roleId);
        return baseMapper.selectDeptListByRoleId(roleId, role.getDeptCheckStrictly());
    }

    /**
     * 根据部门ID查询信息
     *
     * @param deptId 部门ID
     * @return 部门信息
     */
    @Cacheable(cacheNames = CacheNames.SYS_DEPT, key = "#deptId")
    @Override
    public SysDeptVo selectDeptById(Long deptId) {
        // 【2026-08-09 修复】跳过租户隔离：部门是租户间共享的元数据。
        //   原因：baseMapper 默认带租户过滤（tenant_id = ?），会导致跨租户看不到部门。
        SysDeptVo dept = TenantHelper.ignore(() -> baseMapper.selectVoById(deptId));
        if (ObjectUtil.isNull(dept)) {
            return null;
        }
        SysDeptVo parentDept = TenantHelper.ignore(() -> baseMapper.selectVoOne(new LambdaQueryWrapper<SysDept>()
            .select(SysDept::getDeptName).eq(SysDept::getDeptId, dept.getParentId())));
        dept.setParentName(ObjectUtils.notNullGetter(parentDept, SysDeptVo::getDeptName));
        return dept;
    }

    @Override
    public List<SysDeptVo> selectDeptByIds(List<Long> deptIds) {
        return baseMapper.selectDeptList(new LambdaQueryWrapper<SysDept>()
            .select(SysDept::getDeptId, SysDept::getDeptName, SysDept::getLeader)
            .eq(SysDept::getStatus, SystemConstants.NORMAL)
            .in(CollUtil.isNotEmpty(deptIds), SysDept::getDeptId, deptIds));
    }

    /**
     * 获取全量部门列表（不应用 @DataPermission 过滤）。
     * 实现：直接调用 baseMapper.selectVoList（绕过 mapper 接口上 @DataPermission 注解），
     *      返回 SysDeptVo 类型供前端直接使用。
     */
    @Override
    public List<SysDeptVo> selectDeptListAll() {
        // 【2026-08-09 修复】跳过租户隔离：部门是租户间共享的元数据。
        //   原因：listAll 用于上级部门下拉，必须保证所有顶级部门都能被选为父部门。
        return TenantHelper.ignore(() -> baseMapper.selectVoList(
            new LambdaQueryWrapper<SysDept>()
                .eq(SysDept::getDelFlag, SystemConstants.NORMAL)
                .orderByAsc(SysDept::getAncestors)
                .orderByAsc(SysDept::getParentId)
                .orderByAsc(SysDept::getOrderNum)
        ));
    }

    /**
     * 通过部门ID查询部门名称
     *
     * @param deptIds 部门ID串逗号分隔
     * @return 部门名称串逗号分隔
     */
    @Override
    public String selectDeptNameByIds(String deptIds) {
        List<String> list = new ArrayList<>();
        for (Long id : StringUtils.splitTo(deptIds, Convert::toLong)) {
            SysDeptVo vo = SpringUtils.getAopProxy(this).selectDeptById(id);
            if (ObjectUtil.isNotNull(vo)) {
                list.add(vo.getDeptName());
            }
        }
        return StringUtils.joinComma(list);
    }

    /**
     * 根据部门ID查询部门负责人
     *
     * @param deptId 部门ID，用于指定需要查询的部门
     * @return 返回该部门的负责人ID
     */
    @Override
    public Long selectDeptLeaderById(Long deptId) {
        SysDeptVo vo = SpringUtils.getAopProxy(this).selectDeptById(deptId);
        return vo.getLeader();
    }

    /**
     * 查询部门
     *
     * @return 部门列表
     */
    @Override
    public List<DeptDTO> selectDeptsByList() {
        List<SysDeptVo> list = baseMapper.selectDeptList(new LambdaQueryWrapper<SysDept>()
            .select(SysDept::getDeptId, SysDept::getDeptName, SysDept::getParentId)
            .eq(SysDept::getStatus, SystemConstants.NORMAL));
        return BeanUtil.copyToList(list, DeptDTO.class);
    }

    /**
     * 根据ID查询所有子部门数（正常状态）
     *
     * @param deptId 部门ID
     * @return 子部门数
     */
    @Override
    public long selectNormalChildrenDeptById(Long deptId) {
        return baseMapper.selectCount(new LambdaQueryWrapper<SysDept>()
            .eq(SysDept::getStatus, SystemConstants.NORMAL)
            .apply(DataBaseHelper.findInSetTemplate("ancestors"), deptId));
    }

    /**
     * 是否存在子节点
     *
     * @param deptId 部门ID
     * @return 结果
     */
    @Override
    public boolean hasChildByDeptId(Long deptId) {
        return baseMapper.exists(new LambdaQueryWrapper<SysDept>()
            .eq(SysDept::getParentId, deptId));
    }

    /**
     * 查询部门是否存在用户
     *
     * @param deptId 部门ID
     * @return 结果 true 存在 false 不存在
     */
    @Override
    public boolean checkDeptExistUser(Long deptId) {
        return userMapper.exists(new LambdaQueryWrapper<SysUser>()
            .eq(SysUser::getDeptId, deptId));
    }

    /**
     * 校验部门名称是否唯一
     *
     * @param dept 部门信息
     * @return 结果
     */
    @Override
    public boolean checkDeptNameUnique(SysDeptBo dept) {
        boolean exist = baseMapper.exists(new LambdaQueryWrapper<SysDept>()
            .eq(SysDept::getDeptName, dept.getDeptName())
            .eq(SysDept::getParentId, dept.getParentId())
            .ne(ObjectUtil.isNotNull(dept.getDeptId()), SysDept::getDeptId, dept.getDeptId()));
        return !exist;
    }

    /**
     * 校验部门是否有数据权限
     *
     * @param deptId 部门id
     */
    @Override
    public void checkDeptDataScope(Long deptId) {
        if (ObjectUtil.isNull(deptId)) {
            return;
        }
        if (LoginHelper.isSuperAdmin()) {
            return;
        }
        if (baseMapper.countDeptById(deptId) == 0) {
            throw new ServiceException("没有权限访问部门数据！");
        }
    }

    /**
     * 新增保存部门信息
     *
     * @param bo 部门信息
     * @return 结果
     */
    @CacheEvict(cacheNames = CacheNames.SYS_DEPT_AND_CHILD, allEntries = true)
    @Override
    public int insertDept(SysDeptBo bo) {
        // 【2026-08-09 调试日志】诊断"上级部门不存在，无法新增"问题：
        // 打印前端提交的 deptName + parentId + 类型，方便判断是前端传错还是后端 selectById 查不到
        System.out.println("[DEPT-DEBUG][insertDept] received deptName=" + bo.getDeptName()
            + ", parentId=" + bo.getParentId() + ", parentIdType=" + (bo.getParentId() == null ? "null" : bo.getParentId().getClass().getName()));

        SysDept dept = MapstructUtils.convert(bo, SysDept.class);
        // 顶级部门（parentId 为 null/0）允许新增，跳过父节点状态校验
        if (ObjectUtil.isNotNull(bo.getParentId()) && bo.getParentId() > 0L) {
            // 【2026-08-09 修复】强制走 TenantHelper.ignore() 跳过租户隔离查找父部门。
            //   原因：baseMapper.selectById 默认会带租户隔离（tenant_id 过滤），
            //   但前端可能从 /system/dept/listAll（也走 selectDeptListAll）拿到其他租户的部门列表，
            //   此时点 + 新增子部门会传"其他租户"的 parentId → selectById 拿不到。
            //   部门表本身是租户间共享的元数据，应跨租户可见。
            SysDept info = TenantHelper.ignore(() -> baseMapper.selectById(bo.getParentId()));
            // 【2026-08-09 调试日志】打印父部门查询结果
            System.out.println("[DEPT-DEBUG][insertDept] selectById(" + bo.getParentId() + ") = " + info);
            if (ObjectUtil.isNull(info)) {
                // 【2026-08-09 调试日志】补充打印数据库中所有 deptId，帮助判断是 ID 错还是数据问题
                System.out.println("[DEPT-DEBUG][insertDept] parent not found! All deptIds in DB:");
                java.util.List<SysDept> all = TenantHelper.ignore(() -> baseMapper.selectList(null));
                for (SysDept d : all) {
                    System.out.println("[DEPT-DEBUG][insertDept]   id=" + d.getDeptId() + " name=" + d.getDeptName()
                        + " delFlag=" + d.getDelFlag() + " status=" + d.getStatus()
                        + " tenantId=" + d.getTenantId());
                }
                throw new ServiceException("上级部门不存在（ID=" + bo.getParentId() + "），可能已被删除或属于其他租户。请刷新部门列表后重试");
            }
            // 如果父节点不为正常状态,则不允许新增子节点
            if (!SystemConstants.NORMAL.equals(info.getStatus())) {
                throw new ServiceException("部门停用，不允许新增");
            }
            dept.setAncestors(info.getAncestors() + StringUtils.SEPARATOR + dept.getParentId());
        } else {
            // 顶级部门：parentId 默认为 0，ancestors 为 ROOT_DEPT_ANCESTORS
            dept.setParentId(0L);
            dept.setAncestors(SystemConstants.ROOT_DEPT_ANCESTORS);
        }
        // 机构编码为空时自动生成 6-8 位数字（全局唯一）
        if (StringUtils.isBlank(dept.getDeptCode())) {
            dept.setDeptCode(generateUniqueDeptCode());
        }
        // 未传入是否启用时，默认启用
        if (StringUtils.isBlank(dept.getIsEnable())) {
            dept.setIsEnable(SystemConstants.NORMAL);
        }
        // 未传入是否审批时，默认否（sys_yes_no 字典值：Y 是 / N 否）
        if (StringUtils.isBlank(dept.getIsApprove())) {
            dept.setIsApprove("N");
        }
        // 副负责人/文员/审批人员 空字符串写库时转为 null（避免存空白 JSON）
        if (StringUtils.isBlank(dept.getDeputyLeader())) {
            dept.setDeputyLeader(null);
        }
        if (StringUtils.isBlank(dept.getClerk())) {
            dept.setClerk(null);
        }
        if (StringUtils.isBlank(dept.getApprovers())) {
            dept.setApprovers(null);
        }
        int result = baseMapper.insert(dept);
        if (result > 0) {
            // 【2026-08-09 缓存一致】新增部门后立即预热 SYS_DEPT_AND_CHILD（新增部门没有缓存），避免下次穿透 DB。
            dataScopeService.primeDeptAndChildCache(dept.getDeptId());
        }
        return result;
    }

    /** 20261019-安全整改（L-7 同类问题的遗漏项）：机构编码属业务标识，随机源须为密码学安全。 */
    private static final SecureRandom ID_RANDOM = new SecureRandom();

    /**
     * 生成全局唯一的 6-8 位机构编码
     */
    private String generateUniqueDeptCode() {
        for (int i = 0; i < 10; i++) {
            // 20261019-安全整改：原用 Hutool RandomUtil.randomInt/randomNumbers，
            // 而 RandomUtil.getRandom() 内部是 ThreadLocalRandom（非密码学）。
            // 取值范围与判定逻辑全部不变：6-8 位、首位非 0、冲突重试 10 次。
            int length = 6 + ID_RANDOM.nextInt(3); // 6-8 位
            StringBuilder sb = new StringBuilder(length);
            for (int j = 0; j < length; j++) {
                sb.append((char) ('0' + ID_RANDOM.nextInt(10)));
            }
            String code = sb.toString();
            // 避免以 0 开头：若首位是 0，替换为 1-9
            if (code.startsWith("0")) {
                code = (1 + ID_RANDOM.nextInt(9)) + code.substring(1);
            }
            boolean exists = baseMapper.exists(new LambdaQueryWrapper<SysDept>()
                .eq(SysDept::getDeptCode, code));
            if (!exists) {
                return code;
            }
        }
        // 兜底：尝试 10 次仍未生成到唯一值，抛异常
        throw new ServiceException("机构编码自动生成失败，请稍后重试");
    }

    /**
     * 修改保存部门信息
     *
     * @param bo 部门信息
     * @return 结果
     */
    @Caching(evict = {
        @CacheEvict(cacheNames = CacheNames.SYS_DEPT, key = "#bo.deptId"),
        @CacheEvict(cacheNames = CacheNames.SYS_DEPT_AND_CHILD, allEntries = true)
    })
    @Override
    @Transactional(rollbackFor = Exception.class)
    public int updateDept(SysDeptBo bo) {
        SysDept dept = MapstructUtils.convert(bo, SysDept.class);
        // 【2026-08-09 修复】跳过租户隔离查找部门：部门是租户间共享的元数据
        SysDept oldDept = TenantHelper.ignore(() -> baseMapper.selectById(dept.getDeptId()));
        if (ObjectUtil.isNull(oldDept)) {
            throw new ServiceException("部门不存在，无法修改");
        }
        if (!oldDept.getParentId().equals(dept.getParentId())) {
            // 如果是新父部门 则校验是否具有新父部门权限 避免越权
            this.checkDeptDataScope(dept.getParentId());
            SysDept newParentDept = TenantHelper.ignore(() -> baseMapper.selectById(dept.getParentId()));
            if (ObjectUtil.isNotNull(newParentDept)) {
                String newAncestors = newParentDept.getAncestors() + StringUtils.SEPARATOR + newParentDept.getDeptId();
                String oldAncestors = oldDept.getAncestors();
                dept.setAncestors(newAncestors);
                updateDeptChildren(dept.getDeptId(), newAncestors, oldAncestors);
            }
        } else {
            dept.setAncestors(oldDept.getAncestors());
        }
        int result = baseMapper.updateById(dept);
        // 如果部门状态为启用，且部门祖级列表不为空，且部门祖级列表不等于根部门祖级列表（如果部门祖级列表不等于根部门祖级列表，则说明存在上级部门）
        if (SystemConstants.NORMAL.equals(dept.getStatus())
            && StringUtils.isNotEmpty(dept.getAncestors())
            && !StringUtils.equals(SystemConstants.ROOT_DEPT_ANCESTORS, dept.getAncestors())) {
            // 如果该部门是启用状态，则启用该部门的所有上级部门
            updateParentDeptStatusNormal(dept);
        }
        if (result > 0) {
            // 【2026-08-09 缓存一致】保存成功后立即主动刷新 Redis 缓存，让下次读取无需穿透 DB。
            // selectDeptById 有 @Cacheable 但 updateDept 已有 @CacheEvict 清掉了。
            // 这里重新从 DB 加载最新数据并写入缓存，避免下一次 selectDeptById 时 cache miss 穿透到 DB。
            primeDeptCache(dept.getDeptId());
            // 【2026-08-09 缓存一致】同步刷新"部门及以下权限"缓存：部门状态、ancestors 变更会影响子部门集合。
            dataScopeService.primeDeptAndChildCache(dept.getDeptId());
        }
        return result;
    }

    /**
     * 修改该部门的父级部门状态
     *
     * @param dept 当前部门
     */
    private void updateParentDeptStatusNormal(SysDept dept) {
        String ancestors = dept.getAncestors();
        Long[] deptIds = Convert.toLongArray(ancestors);
        baseMapper.update(null, new LambdaUpdateWrapper<SysDept>()
            .set(SysDept::getStatus, SystemConstants.NORMAL)
            .in(SysDept::getDeptId, Arrays.asList(deptIds)));
        // 【2026-08-09 缓存一致】更新父部门状态后立刻预热缓存，避免缓存里还是旧状态
        for (Long pid : deptIds) {
            primeDeptCache(pid);
        }
    }

    /**
     * 修改子元素关系
     *
     * @param deptId       被修改的部门ID
     * @param newAncestors 新的父ID集合
     * @param oldAncestors 旧的父ID集合
     */
    private void updateDeptChildren(Long deptId, String newAncestors, String oldAncestors) {
        List<SysDept> children = baseMapper.selectList(new LambdaQueryWrapper<SysDept>()
            .apply(DataBaseHelper.findInSetTemplate("ancestors"), deptId));
        List<SysDept> list = new ArrayList<>();
        for (SysDept child : children) {
            SysDept dept = new SysDept();
            dept.setDeptId(child.getDeptId());
            dept.setAncestors(child.getAncestors().replaceFirst(oldAncestors, newAncestors));
            list.add(dept);
        }
        if (CollUtil.isNotEmpty(list)) {
            if (baseMapper.updateBatchById(list)) {
                // 【2026-08-09 缓存一致】evict 后立刻预热，保证子部门缓存也是最新的
                list.forEach(dept -> {
                    CacheUtils.evict(CacheNames.SYS_DEPT, dept.getDeptId());
                    primeDeptCache(dept.getDeptId());
                });
            }
        }
    }

    /**
     * 删除部门管理信息
     *
     * @param deptId 部门ID
     * @return 结果
     */
    @Caching(evict = {
        @CacheEvict(cacheNames = CacheNames.SYS_DEPT, key = "#deptId"),
        @CacheEvict(cacheNames = CacheNames.SYS_DEPT_AND_CHILD, key = "#deptId")
    })
    @Override
    public int deleteDeptById(Long deptId) {
        return baseMapper.deleteById(deptId);
    }


    /**
     * 根据部门 ID 列表查询部门名称映射关系
     *
     * @param deptIds 部门 ID 列表
     * @return Map，其中 key 为部门 ID，value 为对应的部门名称
     */
    @Override
    public Map<Long, String> selectDeptNamesByIds(List<Long> deptIds) {
        if (CollUtil.isEmpty(deptIds)) {
            return Collections.emptyMap();
        }
        List<SysDept> list = baseMapper.selectList(
            new LambdaQueryWrapper<SysDept>()
                .select(SysDept::getDeptId, SysDept::getDeptName)
                .in(SysDept::getDeptId, deptIds)
        );
        return StreamUtils.toMap(list, SysDept::getDeptId, SysDept::getDeptName);
    }

    /**
     * 【2026-08-09 缓存一致】主动刷新单个部门缓存到 Redis。
     *
     * 与 selectDeptById 共用同一个 cacheNames=SYS_DEPT，同样的 #deptId 作为 key。
     * 调用后 Redis 里就有最新数据，下一次 selectDeptById 直接命中缓存（不会穿透到 DB）。
     *
     * 注意：不能直接调 selectDeptById，因为同类自调用会绕过 Spring AOP 代理，
     * 导致 @Cacheable 不会真正写缓存。这里手动用 CacheUtils.put 写入。
     *
     * @param deptId 部门ID
     */
    public void primeDeptCache(Long deptId) {
        if (deptId == null) return;
        try {
            // 【2026-08-09 修复】跳过租户隔离：部门是租户间共享的元数据
            // 重新从 DB 加载，与 selectDeptById 方法体保持一致（包括 parentName 补全）
            SysDeptVo dept = TenantHelper.ignore(() -> baseMapper.selectVoById(deptId));
            if (ObjectUtil.isNull(dept)) {
                return;
            }
            SysDeptVo parentDept = TenantHelper.ignore(() -> baseMapper.selectVoOne(new LambdaQueryWrapper<SysDept>()
                .select(SysDept::getDeptName).eq(SysDept::getDeptId, dept.getParentId())));
            dept.setParentName(ObjectUtils.notNullGetter(parentDept, SysDeptVo::getDeptName));
            // 直接写入 Redis 缓存（key 与 @Cacheable(SYS_DEPT, key = #deptId) 一致）
            CacheUtils.put(CacheNames.SYS_DEPT, deptId, dept);
        } catch (Exception ex) {
            // 缓存预热失败不影响主流程
            System.out.println("[DEPT-DEBUG][primeDeptCache] 预热缓存失败 deptId=" + deptId + " err=" + ex.getMessage());
        }
    }

    /**
     * 【2026-08-09 缓存一致】批量刷新全量部门的 Redis 缓存。
     *
     * 用于新增/修改/删除后，确保所有部门的缓存都是最新的。
     * 代价：会触发一次全表 SELECT + N 次 Redis SET，但比逐个查询 DB 更快。
     */
    public void primeAllDeptCache() {
        try {
            // 【2026-08-09 修复】跳过租户隔离
            List<SysDeptVo> all = TenantHelper.ignore(() -> baseMapper.selectVoList(
                new LambdaQueryWrapper<SysDept>()
                    .eq(SysDept::getDelFlag, SystemConstants.NORMAL)
                    .orderByAsc(SysDept::getAncestors)
                    .orderByAsc(SysDept::getParentId)
                    .orderByAsc(SysDept::getOrderNum)
            ));
            if (CollUtil.isEmpty(all)) return;
            // 父部门名批量映射
            Map<Long, String> parentNames = new HashMap<>();
            for (SysDeptVo d : all) {
                if (d.getParentId() != null && d.getParentId() > 0L) {
                    parentNames.computeIfAbsent(d.getParentId(), pid -> {
                        SysDeptVo p = all.stream()
                            .filter(x -> x.getDeptId().equals(pid))
                            .findFirst().orElse(null);
                        return p != null ? p.getDeptName() : null;
                    });
                }
            }
            for (SysDeptVo d : all) {
                if (d.getParentId() != null && d.getParentId() > 0L) {
                    d.setParentName(parentNames.get(d.getParentId()));
                }
                CacheUtils.put(CacheNames.SYS_DEPT, d.getDeptId(), d);
            }
        } catch (Exception ex) {
            System.out.println("[DEPT-DEBUG][primeAllDeptCache] 批量预热缓存失败 err=" + ex.getMessage());
        }
    }

}
